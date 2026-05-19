"""竞品对比报告：双折线趋势说明 + Markdown 报告 + 竞品 Agent 问答。"""

import json
import os
from typing import Any

from agents.deepseek import call_deepseek, parse_json_response


def _deepseek_configured() -> bool:
    key = (os.getenv("DEEPSEEK_API_KEY") or "").strip()
    return key not in ("", "your-key-here", "your_deepseek_api_key_here")
from compare_insight import filter_insights, collect_allowed_names

REPORT_SYSTEM = """你是电商竞品分析顾问。仅根据 retrieval JSON 中的事实撰写 Markdown 对比报告。
禁止编造未出现的商品、价格、GMV。结构：
## 对比概览
## 价格与匹配 SKU
## 自营优势与风险
## 建议动作（3条以内）
全文中文，简洁。"""

AGENT_SYSTEM = """你是竞品分析助手。仅根据 retrieval JSON 回答用户关于竞品/自营对比的问题。
禁止编造数据。回答简洁，引用具体商品名与数字。"""


def fallback_compare_report(retrieval: dict[str, Any]) -> str:
    matched = retrieval.get("matchedPairs") or []
    alerts = retrieval.get("ruleAlerts") or []
    lines = [
        "## 对比概览",
        f"- 已匹配 SKU：{len(matched)} 个",
        f"- 规则预警：{len(alerts)} 条",
        "",
        "## 价格与匹配 SKU",
    ]
    for p in matched[:8]:
        lines.append(
            f"- **{p.get('ownProductName')}** ↔ {p.get('competitorProductName')}，"
            f"竞品价 {p.get('competitorPrice')}，自营近7天 GMV {p.get('ownGmv7d')}"
        )
    if not matched:
        lines.append("- 暂无匹配商品，请确认自营订单与竞品 CSV 商品名相近")
    lines.extend(["", "## 自营优势与风险"])
    if alerts:
        for a in alerts[:5]:
            lines.append(f"- {a.get('title')}：{a.get('content')}")
    else:
        lines.append("- 未发现明显价格劣势预警")
    lines.extend(
        [
            "",
            "## 建议动作",
            "1. 对价格预警 SKU 复核定价与促销",
            "2. 补充竞品 CSV 覆盖更多对标 SKU",
            "3. 配置有效 DEEPSEEK_API_KEY 后可生成完整 AI 报告",
            "",
            "*本报告由规则引擎生成（DeepSeek 暂不可用）*",
        ]
    )
    return "\n".join(lines)


async def generate_compare_report(retrieval: dict[str, Any]) -> dict[str, Any]:
    user_content = json.dumps(retrieval, ensure_ascii=False, indent=2)
    usage: dict[str, Any] = {}
    try:
        raw, usage = await call_deepseek(REPORT_SYSTEM, user_content, json_mode=False)
        content = raw.strip()
    except Exception as e:
        if _deepseek_configured():
            raise RuntimeError(f"DeepSeek 调用失败: {e}") from e
        content = fallback_compare_report(retrieval)
    return {
        "reportMarkdown": content,
        "usage": {
            "prompt_tokens": usage.get("prompt_tokens", 0),
            "completion_tokens": usage.get("completion_tokens", 0),
        },
    }


async def compare_agent_query(retrieval: dict[str, Any], question: str) -> dict[str, Any]:
    payload = {**retrieval, "userQuestion": question}
    user_content = json.dumps(payload, ensure_ascii=False, indent=2)
    raw, usage = await call_deepseek(AGENT_SYSTEM, user_content, json_mode=False)
    return {
        "answer": raw.strip(),
        "usage": {
            "prompt_tokens": usage.get("prompt_tokens", 0),
            "completion_tokens": usage.get("completion_tokens", 0),
        },
    }


def merge_dual_trends(own_trends: list[dict], competitor_trends: list[dict]) -> dict[str, Any]:
    """合并自营与竞品按日的 GMV 序列，供双折线图。"""
    dates: list[str] = []
    seen: set[str] = set()
    for p in own_trends + competitor_trends:
        d = str(p.get("date") or "")
        if d and d not in seen:
            seen.add(d)
            dates.append(d)
    dates.sort()

    own_map = {str(p.get("date")): float(p.get("value") or 0) for p in own_trends}
    comp_map = {str(p.get("date")): float(p.get("value") or 0) for p in competitor_trends}
    return {
        "dates": dates,
        "ownGmv": [own_map.get(d, 0) for d in dates],
        "competitorGmv": [comp_map.get(d, 0) for d in dates],
    }
