"""竞品快照 CSV 入库 competitor_items。"""



import json

from datetime import date, datetime

from pathlib import Path

from typing import Any



import pandas as pd

from sqlalchemy import text



from analyzer import load_dataframe

from db_connection import get_engine



CANONICAL_COLUMNS = ["商品名", "价格", "销量", "排名", "快照日期"]



PRODUCT_ALIASES = [

    "商品名",

    "product_name",

    "产品名称",

    "标题",

    "商品",

    "商品名称",

    "品名",

    "名称",

    "name",

    "title",

    "sku_name",

]

PRICE_ALIASES = [

    "价格",

    "price",

    "售价",

    "单价",

    "金额",

    "amount",

    "标价",

    "现价",

]

SALES_ALIASES = ["销量", "sales", "月销量", "sales_est", "数量", "qty", "预估销量"]

DATE_ALIASES = ["快照日期", "snapshot_date", "日期", "抓取日期", "date", "统计日期", "时间"]

RANK_ALIASES = ["排名", "rank", "备注", "rank_note", "BSR", "类目排名"]





def _find_col(df: pd.DataFrame, keys: list[str]) -> str | None:

    cols = {str(c).strip().lower(): c for c in df.columns}

    for k in keys:

        if k.lower() in cols:

            return cols[k.lower()]

    for c in df.columns:

        for k in keys:

            if k.lower() in str(c).lower():

                return c

    return None





def _guess_product_col(df: pd.DataFrame) -> str | None:

    skip = set()

    for aliases in (PRICE_ALIASES, SALES_ALIASES, DATE_ALIASES, RANK_ALIASES):

        col = _find_col(df, aliases)

        if col:

            skip.add(col)

    for c in df.columns:

        if c in skip:

            continue

        series = df[c].dropna()

        if series.empty:

            continue

        sample = series.astype(str).head(20)

        if sample.str.match(r"^\d+(\.\d+)?$").mean() < 0.6:

            return c

    return df.columns[0] if len(df.columns) else None





def normalize_competitor_dataframe(df: pd.DataFrame) -> tuple[pd.DataFrame, list[str]]:

    """将任意列名整理为系统标准列，缺失字段用合理默认值补全。"""

    warnings: list[str] = []

    if df is None or df.empty:

        raise ValueError("文件为空或无法解析")



    work = df.copy()

    product_src = _find_col(work, PRODUCT_ALIASES) or _guess_product_col(work)

    price_src = _find_col(work, PRICE_ALIASES)

    sales_src = _find_col(work, SALES_ALIASES)

    date_src = _find_col(work, DATE_ALIASES)

    rank_src = _find_col(work, RANK_ALIASES)



    if not product_src:

        raise ValueError("无法识别商品名列，请确保 CSV 至少包含一列商品/标题类文本")



    if not price_src:

        warnings.append("未识别价格列，已按 0 填充")

    if not date_src:

        warnings.append("未识别日期列，已使用当天作为快照日期")

    if not sales_src:

        warnings.append("未识别销量列，估算 GMV 时按销量 1 计")



    out = pd.DataFrame()

    out["商品名"] = work[product_src].astype(str).str.strip()



    if price_src:

        out["价格"] = pd.to_numeric(work[price_src], errors="coerce").fillna(0)

    else:

        out["价格"] = 0.0



    if sales_src:

        out["销量"] = pd.to_numeric(work[sales_src], errors="coerce").fillna(1).astype(int)

    else:

        out["销量"] = 1



    if rank_src:

        out["排名"] = work[rank_src].astype(str).where(work[rank_src].notna(), "")

    else:

        out["排名"] = ""



    if date_src:

        parsed = pd.to_datetime(work[date_src], errors="coerce")

        out["快照日期"] = parsed.dt.strftime("%Y-%m-%d")

        out.loc[parsed.isna(), "快照日期"] = date.today().isoformat()

    else:

        out["快照日期"] = date.today().isoformat()



    out = out[out["商品名"].str.len() > 0]

    out = out[~out["商品名"].str.lower().isin({"nan", "none", "null"})]

    return out[CANONICAL_COLUMNS], warnings





def save_normalized_file(df: pd.DataFrame, file_path: str) -> str:

    """将整理后的数据写回上传文件（统一为 UTF-8 CSV）。"""

    path = Path(file_path)

    target = path.with_suffix(".csv") if path.suffix.lower() in (".xlsx", ".xls") else path

    df.to_csv(target, index=False, encoding="utf-8-sig")

    return str(target)





def dataframe_to_items(

    df: pd.DataFrame, file_id: int, user_id: int, shop_id: int

) -> list[dict[str, Any]]:

    normalized, _ = normalize_competitor_dataframe(df)

    rows: list[dict[str, Any]] = []

    for _, row in normalized.iterrows():

        pname = str(row["商品名"]).strip()

        if not pname:

            continue

        price = float(row["价格"]) if pd.notna(row["价格"]) else 0.0

        sales = int(float(row["销量"])) if pd.notna(row["销量"]) else 1

        snap = pd.to_datetime(row["快照日期"], errors="coerce")

        snap_date = snap.date() if hasattr(snap, "date") and pd.notna(snap) else date.today()

        rank_note = str(row["排名"])[:128] if pd.notna(row["排名"]) and str(row["排名"]).strip() else None

        rows.append(

            {

                "file_id": file_id,

                "user_id": user_id,

                "shop_id": shop_id,

                "product_name": pname[:255],

                "price": price,

                "sales_est": sales,

                "rank_note": rank_note,

                "snapshot_date": snap_date,

                "raw_json": json.dumps(row.to_dict(), ensure_ascii=False, default=str),

            }

        )

    return rows





def validate_competitor_file(file_path: str) -> dict[str, Any]:

    """上传前检查：先自动整理列名，仅在没有有效商品行时报错。"""

    df = load_dataframe(file_path)

    try:

        normalized, warnings = normalize_competitor_dataframe(df)

    except ValueError as e:

        return {

            "valid": False,

            "errors": [str(e)],

            "warnings": [],

            "columns": [str(c) for c in df.columns],

            "rowCount": int(len(df)),

            "validProductRows": 0,

            "normalizedColumns": CANONICAL_COLUMNS,

        }



    valid_rows = int((normalized["商品名"].str.len() > 0).sum())

    errors: list[str] = []

    if valid_rows == 0:

        errors.append("未找到有效商品行")



    return {

        "valid": len(errors) == 0,

        "errors": errors,

        "warnings": warnings,

        "columns": [str(c) for c in df.columns],

        "normalizedColumns": CANONICAL_COLUMNS,

        "rowCount": int(len(df)),

        "validProductRows": valid_rows,

        "templateHint": "系统会自动整理为：商品名, 价格, 销量, 排名, 快照日期",

    }





def import_competitor_file(file_path: str, file_id: int, owner_user_id: int, shop_id: int) -> dict[str, Any]:

    df = load_dataframe(file_path)

    normalized, warnings = normalize_competitor_dataframe(df)

    saved_path = save_normalized_file(normalized, file_path)

    items = dataframe_to_items(normalized, file_id, owner_user_id, shop_id)

    if not items:

        raise ValueError("整理后仍无有效商品行，请检查 CSV 是否包含商品名称")



    engine = get_engine()

    with engine.begin() as conn:

        conn.execute(text("DELETE FROM competitor_items WHERE file_id = :fid"), {"fid": file_id})

        conn.execute(

            text(

                """

                INSERT INTO competitor_items (

                    file_id, user_id, shop_id, product_name, price, sales_est,

                    rank_note, snapshot_date, raw_json

                ) VALUES (

                    :file_id, :user_id, :shop_id, :product_name, :price, :sales_est,

                    :rank_note, :snapshot_date, :raw_json

                )

                """

            ),

            items,

        )

    return {

        "imported": len(items),

        "fileId": file_id,

        "normalized": True,

        "normalizedPath": saved_path,

        "warnings": warnings,

    }


