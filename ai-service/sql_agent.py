import re
from typing import Any

from sqlalchemy import text

from agents.deepseek import call_deepseek, parse_json_response
from db_connection import get_engine
from order_importer import get_sql_data_context

SQL_AGENT_PROMPT_TEMPLATE = """你是 SQL Agent，将自然语言转为 PostgreSQL 查询。
表 orders 字段：order_id, user_id, product_name, amount, quantity, created_at, file_id, owner_user_id。

{scope_rules}

数据上下文（必须遵守）：
- 当前可查行数：{row_count}
- 数据时间范围：{date_from} 至 {date_to}
- 「上周/最近一周」指数据范围内按 created_at 排序的最后 7 个自然日，不要用 CURRENT_DATE 推算
- 若无数据，SQL 仍须带正确 WHERE，可能返回空结果

规则：
1. 只生成单条 SELECT，禁止 INSERT/UPDATE/DELETE 等
2. 使用 product_name 表示商品名
3. 聚合销量用 SUM(quantity)

输出严格 JSON：{{"sql": "SELECT ...", "explanation": "中文解释"}}"""

_FORBIDDEN = re.compile(
    r"\b(INSERT|UPDATE|DELETE|DROP|TRUNCATE|ALTER|CREATE|GRANT|REVOKE|EXEC|EXECUTE)\b",
    re.IGNORECASE,
)


def validate_sql(sql: str) -> None:
    stripped = sql.strip().rstrip(";")
    if not stripped.upper().startswith("SELECT"):
        raise ValueError("仅允许 SELECT 查询")
    if _FORBIDDEN.search(stripped):
        raise ValueError("SQL 包含禁止的关键字")
    if ";" in stripped:
        raise ValueError("不允许多条 SQL 语句")


def _build_sql_prompt(ctx: dict[str, Any]) -> str:
    file_id = ctx.get("file_id")
    owner_user_id = ctx.get("owner_user_id")
    if file_id is not None:
        scope = (
            f"4. 必须包含 WHERE file_id = {file_id}（或子查询同等过滤），只查当前上传文件的数据"
        )
    elif owner_user_id is not None:
        scope = (
            f"4. 必须包含 WHERE owner_user_id = {owner_user_id}，只查当前用户导入的数据"
        )
    else:
        scope = "4. 未指定文件时可查全表 orders"

    return SQL_AGENT_PROMPT_TEMPLATE.format(
        scope_rules=scope,
        row_count=ctx.get("row_count", 0),
        date_from=ctx.get("date_from") or "无",
        date_to=ctx.get("date_to") or "无",
    )


async def run_sql_agent(
    question: str,
    *,
    file_id: int | None = None,
    owner_user_id: int | None = None,
) -> dict[str, Any]:
    ctx = get_sql_data_context(file_id, owner_user_id)
    if ctx["row_count"] == 0:
        return {
            "sql": None,
            "columns": [],
            "rows": [],
            "explanation": (
                "当前文件尚未同步到数据库，请先上传 CSV/Excel 并等待导入完成，"
                "或换一个已导入的文件再查询。"
            ),
            "dataContext": ctx,
        }

    system_prompt = _build_sql_prompt(ctx)
    raw, usage = await call_deepseek(
        system_prompt,
        f"用户问题：{question}",
        json_mode=True,
    )
    parsed = parse_json_response(raw)
    sql = (parsed.get("sql") or "").strip()
    explanation = parsed.get("explanation") or ""

    validate_sql(sql)

    engine = get_engine()
    with engine.connect() as conn:
        result = conn.execute(text(sql))
        rows = result.fetchall()
        columns = list(result.keys())

    serializable_rows = [
        [str(cell) if cell is not None else None for cell in row] for row in rows
    ]

    return {
        "sql": sql,
        "columns": columns,
        "rows": serializable_rows,
        "explanation": explanation,
        "dataContext": ctx,
        "usage": usage,
    }
