import json
import os
from pathlib import Path

import httpx
import pandas as pd

from prompts import ANALYST_SYSTEM_PROMPT

COLUMN_ALIASES = {
    "销量": ["销量", "数量", "sales", "qty"],
    "金额": ["金额", "gmv", "销售额", "amount", "price"],
    "转化率": ["转化率", "conversion", "conversion_rate"],
    "下单时间": ["下单时间", "订单时间", "时间", "date", "order_time"],
    "商品名": ["商品名", "商品", "product", "product_name"],
}


def _find_column(df: pd.DataFrame, keys: list[str]) -> str | None:
    cols_lower = {c.lower(): c for c in df.columns}
    for key in keys:
        if key in df.columns:
            return key
        if key.lower() in cols_lower:
            return cols_lower[key.lower()]
    return None


def load_dataframe(file_path: str) -> pd.DataFrame:
    path = Path(file_path)
    if not path.exists():
        raise FileNotFoundError(f"文件不存在: {file_path}")
    if path.suffix.lower() == ".csv":
        return pd.read_csv(path, encoding="utf-8-sig")
    if path.suffix.lower() in (".xlsx", ".xls"):
        return pd.read_excel(path)
    raise ValueError("仅支持 csv / xlsx")


def extract_metrics(df: pd.DataFrame) -> dict:
    sales_col = _find_column(df, COLUMN_ALIASES["销量"])
    amount_col = _find_column(df, COLUMN_ALIASES["金额"])
    conv_col = _find_column(df, COLUMN_ALIASES["转化率"])
    time_col = _find_column(df, COLUMN_ALIASES["下单时间"])
    product_col = _find_column(df, COLUMN_ALIASES["商品名"])

    total_sales = float(df[sales_col].sum()) if sales_col else float(len(df))
    gmv = float(df[amount_col].sum()) if amount_col else 0.0
    conversion_rate = float(df[conv_col].mean()) if conv_col else 0.0
    avg_order_value = gmv / total_sales if total_sales > 0 else 0.0

    sales_trend = []
    gmv_by_product = []
    if time_col and sales_col:
        tmp = df.copy()
        tmp[time_col] = pd.to_datetime(tmp[time_col], errors="coerce")
        tmp = tmp.dropna(subset=[time_col])
        daily = tmp.groupby(tmp[time_col].dt.date)[sales_col].sum().reset_index()
        daily.columns = ["date", "sales"]
        daily["date"] = daily["date"].astype(str)
        sales_trend = daily.tail(30).to_dict(orient="records")
    elif sales_col:
        sales_trend = [{"date": f"第{i+1}天", "sales": float(v)} for i, v in enumerate(df[sales_col].head(30))]

    if product_col and amount_col:
        prod = df.groupby(product_col)[amount_col].sum().reset_index()
        prod.columns = ["product", "gmv"]
        gmv_by_product = prod.to_dict(orient="records")

    return {
        "totalSales": round(total_sales, 2),
        "gmv": round(gmv, 2),
        "conversionRate": round(conversion_rate, 4),
        "avgOrderValue": round(avg_order_value, 2),
        "salesTrend": sales_trend,
        "gmvByProduct": gmv_by_product,
    }


async def call_deepseek(metrics: dict) -> dict:
    api_key = os.getenv("DEEPSEEK_API_KEY")
    if not api_key:
        raise RuntimeError("未配置 DEEPSEEK_API_KEY")

    user_content = json.dumps(metrics, ensure_ascii=False)
    payload = {
        "model": "deepseek-chat",
        "messages": [
            {"role": "system", "content": ANALYST_SYSTEM_PROMPT},
            {"role": "user", "content": f"请分析以下电商指标数据：\n{user_content}"},
        ],
        "response_format": {"type": "json_object"},
    }
    async with httpx.AsyncClient(timeout=120.0) as client:
        resp = await client.post(
            "https://api.deepseek.com/chat/completions",
            headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
            json=payload,
        )
        resp.raise_for_status()
        data = resp.json()
        content = data["choices"][0]["message"]["content"]
        return json.loads(content), data.get("usage", {})


def fallback_ai_result(metrics: dict) -> dict:
    return {
        "summary": (
            f"本期总销量 {metrics['totalSales']}，GMV {metrics['gmv']} 元，"
            f"平均转化率 {metrics['conversionRate']:.2%}，客单价 {metrics['avgOrderValue']} 元。"
        ),
        "metrics": {
            "totalSales": metrics["totalSales"],
            "gmv": metrics["gmv"],
            "conversionRate": metrics["conversionRate"],
            "avgOrderValue": metrics["avgOrderValue"],
            "salesTrend": "平稳",
            "conversionStatus": "正常",
            "avgOrderValueTrend": "平稳",
        },
        "suggestions": [
            "关注高 GMV 商品，加大曝光与库存准备",
            "对转化率偏低渠道做 A/B 测试优化落地页",
            "设置老客复购券，提升客单价与复购率",
        ],
    }


async def analyze_file(file_id: int, file_path: str) -> dict:
    df = load_dataframe(file_path)
    metrics_raw = extract_metrics(df)
    chart_data = {
        "salesTrend": metrics_raw.get("salesTrend", []),
        "gmvByProduct": metrics_raw.get("gmvByProduct", []),
    }
    ai_input = {k: v for k, v in metrics_raw.items() if k not in ("salesTrend", "gmvByProduct")}

    try:
        ai_result, usage = await call_deepseek(ai_input)
    except Exception:
        ai_result = fallback_ai_result(ai_input)
        usage = {}

    return {
        "fileId": file_id,
        "summary": ai_result.get("summary", ""),
        "metrics": ai_result.get("metrics", ai_input),
        "suggestions": ai_result.get("suggestions", []),
        "chartData": chart_data,
        "usage": usage,
    }
