from datetime import timedelta

import pandas as pd

from analyzer import COLUMN_ALIASES, _find_column, load_dataframe

USER_ID_ALIASES = ["用户ID", "user_id", "userid", "买家ID"]


def _find_user_col(df: pd.DataFrame) -> str | None:
    return _find_column(df, USER_ID_ALIASES)


def extract_sales_metrics(df: pd.DataFrame) -> dict:
    sales_col = _find_column(df, COLUMN_ALIASES["销量"])
    amount_col = _find_column(df, COLUMN_ALIASES["金额"])
    conv_col = _find_column(df, COLUMN_ALIASES["转化率"])
    time_col = _find_column(df, COLUMN_ALIASES["下单时间"])
    product_col = _find_column(df, COLUMN_ALIASES["商品名"])

    total_orders = int(len(df))
    gmv = float(df[amount_col].sum()) if amount_col else 0.0
    total_qty = float(df[sales_col].sum()) if sales_col else float(total_orders)
    conversion_rate = float(df[conv_col].mean()) if conv_col else 0.0
    avg_order_value = gmv / total_qty if total_qty > 0 else 0.0

    daily_sales_trend: list[dict] = []
    if time_col and sales_col:
        tmp = df.copy()
        tmp[time_col] = pd.to_datetime(tmp[time_col], errors="coerce")
        tmp = tmp.dropna(subset=[time_col])
        daily = tmp.groupby(tmp[time_col].dt.date)[sales_col].sum().reset_index()
        daily.columns = ["date", "sales"]
        daily["date"] = daily["date"].astype(str)
        daily_sales_trend = daily.tail(7).to_dict(orient="records")
    elif sales_col:
        daily_sales_trend = [
            {"date": f"第{i+1}天", "sales": float(v)} for i, v in enumerate(df[sales_col].tail(7))
        ]

    top_products: list[dict] = []
    if product_col and sales_col:
        prod = df.groupby(product_col)[sales_col].sum().reset_index()
        prod.columns = ["product", "sales"]
        top_products = prod.sort_values("sales", ascending=False).head(5).to_dict(orient="records")

    product_mom_drop: list[dict] = []
    if time_col and product_col and sales_col:
        tmp = df.copy()
        tmp[time_col] = pd.to_datetime(tmp[time_col], errors="coerce")
        tmp = tmp.dropna(subset=[time_col])
        if not tmp.empty:
            mid = tmp[time_col].median()
            first = tmp[tmp[time_col] <= mid].groupby(product_col)[sales_col].sum()
            second = tmp[tmp[time_col] > mid].groupby(product_col)[sales_col].sum()
            for prod_name in first.index.union(second.index):
                a = float(first.get(prod_name, 0))
                b = float(second.get(prod_name, 0))
                if a > 0:
                    change = (b - a) / a
                    if change < -0.3:
                        product_mom_drop.append(
                            {"product": str(prod_name), "change_pct": round(change * 100, 1)}
                        )

    return {
        "total_orders": total_orders,
        "gmv": round(gmv, 2),
        "avg_order_value": round(avg_order_value, 2),
        "conversion_rate": round(conversion_rate, 4),
        "daily_sales_trend": daily_sales_trend,
        "top_products": top_products,
        "product_mom_drop": product_mom_drop,
    }


def extract_user_metrics(df: pd.DataFrame) -> dict:
    user_col = _find_user_col(df)
    time_col = _find_column(df, COLUMN_ALIASES["下单时间"])
    amount_col = _find_column(df, COLUMN_ALIASES["金额"])

    if not user_col:
        return {
            "total_users": 0,
            "new_users": 0,
            "returning_users": 0,
            "churn_users": 0,
            "purchase_frequency": {},
            "high_value_users": [],
            "churn_rate": 0.0,
            "note": "数据中无用户ID列，无法计算用户画像",
        }

    tmp = df.copy()
    if time_col:
        tmp[time_col] = pd.to_datetime(tmp[time_col], errors="coerce")
    else:
        tmp["__idx_time"] = range(len(tmp))
        time_col = "__idx_time"

    user_orders = tmp.groupby(user_col).agg(
        order_count=(user_col, "count"),
        first_purchase=(time_col, "min"),
        last_purchase=(time_col, "max"),
        total_amount=(amount_col, "sum") if amount_col else (user_col, "count"),
    ).reset_index()

    total_users = len(user_orders)
    new_users = int((user_orders["order_count"] == 1).sum())
    returning_users = int((user_orders["order_count"] > 1).sum())

    churn_users = 0
    if time_col != "__idx_time" and total_users > 0:
        ref = tmp[time_col].max()
        if pd.notna(ref):
            cutoff = ref - timedelta(days=30)
            churn_users = int((user_orders["last_purchase"] < cutoff).sum())

    churn_rate = churn_users / total_users if total_users else 0.0
    retention_rate = returning_users / total_users if total_users else 0.0

    freq_bins = {"1次": 0, "2-3次": 0, "4次及以上": 0}
    for c in user_orders["order_count"]:
        if c == 1:
            freq_bins["1次"] += 1
        elif c <= 3:
            freq_bins["2-3次"] += 1
        else:
            freq_bins["4次及以上"] += 1

    high_value_users: list[dict] = []
    if amount_col and total_users > 0:
        threshold = user_orders["total_amount"].quantile(0.8)
        top = user_orders[user_orders["total_amount"] >= threshold].head(5)
        high_value_users = [
            {
                "user_id": str(row[user_col]),
                "total_amount": round(float(row["total_amount"]), 2),
                "order_count": int(row["order_count"]),
            }
            for _, row in top.iterrows()
        ]

    return {
        "total_users": total_users,
        "new_users": new_users,
        "returning_users": returning_users,
        "churn_users": churn_users,
        "churn_rate": round(churn_rate, 4),
        "retention_rate": round(retention_rate, 4),
        "purchase_frequency": freq_bins,
        "high_value_users": high_value_users,
    }


def build_data_summary(file_path: str) -> dict:
    df = load_dataframe(file_path)
    return {
        "sales": extract_sales_metrics(df),
        "user_behavior": extract_user_metrics(df),
    }
