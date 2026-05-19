"""将上传的 CSV/Excel 转为标准 orders 表记录，供 SQL Agent 查询。"""

from datetime import datetime
from typing import Any

import pandas as pd
from sqlalchemy import text

from analyzer import COLUMN_ALIASES, _find_column, load_dataframe
from db_connection import get_engine

USER_ID_ALIASES = ["用户ID", "user_id", "userid", "买家ID"]
ORDER_ID_ALIASES = ["订单号", "order_id", "订单ID", "order_no"]


def _find_col(df: pd.DataFrame, keys: list[str]) -> str | None:
    return _find_column(df, keys)


def dataframe_to_orders(df: pd.DataFrame, file_id: int, owner_user_id: int) -> list[dict[str, Any]]:
    sales_col = _find_col(df, COLUMN_ALIASES["销量"])
    amount_col = _find_col(df, COLUMN_ALIASES["金额"])
    time_col = _find_col(df, COLUMN_ALIASES["下单时间"])
    product_col = _find_col(df, COLUMN_ALIASES["商品名"])
    user_col = _find_col(df, USER_ID_ALIASES)
    order_col = _find_col(df, ORDER_ID_ALIASES)

    rows: list[dict[str, Any]] = []
    for idx, row in df.iterrows():
        order_id = (
            str(row[order_col])
            if order_col and order_col in row.index and pd.notna(row[order_col])
            else f"F{file_id}_{idx}"
        )
        customer_id = (
            str(row[user_col])
            if user_col and user_col in row.index and pd.notna(row[user_col])
            else f"U{owner_user_id}_{idx}"
        )
        product_name = (
            str(row[product_col])
            if product_col and product_col in row.index and pd.notna(row[product_col])
            else "未知商品"
        )
        quantity = (
            int(float(row[sales_col]))
            if sales_col and sales_col in row.index and pd.notna(row[sales_col])
            else 1
        )
        amount = (
            float(row[amount_col])
            if amount_col and amount_col in row.index and pd.notna(row[amount_col])
            else 0.0
        )

        if time_col and time_col in row.index and pd.notna(row[time_col]):
            created_at = pd.to_datetime(row[time_col], errors="coerce")
        else:
            created_at = pd.NaT
        if pd.isna(created_at):
            created_at = datetime.now()

        rows.append(
            {
                "order_id": order_id[:64],
                "user_id": customer_id[:64],
                "product_name": product_name[:255],
                "amount": round(amount, 2),
                "quantity": max(quantity, 1),
                "created_at": created_at.to_pydatetime() if hasattr(created_at, "to_pydatetime") else created_at,
                "file_id": file_id,
                "owner_user_id": owner_user_id,
            }
        )
    return rows


def import_file_to_orders(file_path: str, file_id: int, owner_user_id: int) -> dict[str, Any]:
    df = load_dataframe(file_path)
    orders = dataframe_to_orders(df, file_id, owner_user_id)
    if not orders:
        return {"imported": 0, "fileId": file_id, "dateFrom": None, "dateTo": None}

    engine = get_engine()
    with engine.begin() as conn:
        conn.execute(
            text("DELETE FROM orders WHERE file_id = :fid"),
            {"fid": file_id},
        )
        conn.execute(
            text(
                """
                INSERT INTO orders (
                    order_id, user_id, product_name, amount, quantity,
                    created_at, file_id, owner_user_id
                ) VALUES (
                    :order_id, :user_id, :product_name, :amount, :quantity,
                    :created_at, :file_id, :owner_user_id
                )
                ON CONFLICT (order_id) DO UPDATE SET
                    user_id = EXCLUDED.user_id,
                    product_name = EXCLUDED.product_name,
                    amount = EXCLUDED.amount,
                    quantity = EXCLUDED.quantity,
                    created_at = EXCLUDED.created_at,
                    file_id = EXCLUDED.file_id,
                    owner_user_id = EXCLUDED.owner_user_id
                """
            ),
            orders,
        )

    dates = [o["created_at"] for o in orders if o.get("created_at")]
    date_from = min(dates).strftime("%Y-%m-%d") if dates else None
    date_to = max(dates).strftime("%Y-%m-%d") if dates else None

    return {
        "imported": len(orders),
        "fileId": file_id,
        "dateFrom": date_from,
        "dateTo": date_to,
    }


def get_sql_data_context(file_id: int | None, owner_user_id: int | None) -> dict[str, Any]:
    engine = get_engine()
    where_parts = []
    params: dict[str, Any] = {}
    if file_id is not None:
        where_parts.append("file_id = :file_id")
        params["file_id"] = file_id
    elif owner_user_id is not None:
        where_parts.append("owner_user_id = :owner_user_id")
        params["owner_user_id"] = owner_user_id

    where_sql = (" WHERE " + " AND ".join(where_parts)) if where_parts else ""

    with engine.connect() as conn:
        stats = conn.execute(
            text(
                f"""
                SELECT COUNT(*) AS cnt,
                       MIN(created_at) AS min_dt,
                       MAX(created_at) AS max_dt
                FROM orders{where_sql}
                """
            ),
            params,
        ).mappings().first()

    cnt = int(stats["cnt"] or 0) if stats else 0
    min_dt = stats["min_dt"] if stats else None
    max_dt = stats["max_dt"] if stats else None

    return {
        "row_count": cnt,
        "date_from": min_dt.strftime("%Y-%m-%d %H:%M:%S") if min_dt else None,
        "date_to": max_dt.strftime("%Y-%m-%d %H:%M:%S") if max_dt else None,
        "file_id": file_id,
        "owner_user_id": owner_user_id,
        "filter_sql": where_sql.strip() or None,
    }
