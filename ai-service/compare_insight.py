"""竞品对比 DeepSeek 解读 + 响应校验（降低幻觉）。"""

import json
import os
from typing import Any

from agents.deepseek import call_deepseek, parse_json_response


def _deepseek_configured() -> bool:
    key = (os.getenv("DEEPSEEK_API_KEY") or "").strip()
    return key not in ("", "your-key-here", "your_deepseek_api_key_here")

COMPARE_SYSTEM_PROMPT = """你是电商运营分析助手。你只能根据用户提供的 retrieval JSON 中的事实作答。
严禁编造 retrieval 中未出现的商品名称、价格、销量、百分比。
若证据不足，请在 summary 中明确写「数据不足」。
必须输出合法 JSON，格式：
{
  "insights": [
    {
      "productName": "必须与 retrieval.allowedProductNames 中某一项完全一致",
      "type": "price_risk|opportunity|neutral",
      "summary": "一句话，仅引用给定数字",
      "evidenceIds": ["M1"]
    }
  ],
  "disclaimer": "基于用户上传表格的对比分析，非实时平台数据"
}
insights 最多 5 条。"""


def filter_insights(parsed: dict[str, Any], allowed_names: set[str]) -> dict[str, Any]:
    """丢弃 productName 不在事实集中的条目（反幻觉）。"""
    allowed = {n.strip() for n in allowed_names if n and str(n).strip()}
    raw = parsed.get("insights") or []
    if not isinstance(raw, list):
        raw = []
    kept = []
    for item in raw:
        if not isinstance(item, dict):
            continue
        pname = str(item.get("productName") or "").strip()
        if pname not in allowed:
            continue
        kept.append(
            {
                "productName": pname,
                "type": str(item.get("type") or "neutral")[:32],
                "summary": str(item.get("summary") or "")[:500],
                "evidenceIds": item.get("evidenceIds") if isinstance(item.get("evidenceIds"), list) else [],
            }
        )
    return {
        "insights": kept[:5],
        "disclaimer": str(parsed.get("disclaimer") or "")[:300],
    }


def collect_allowed_names(retrieval: dict[str, Any]) -> set[str]:
    names: set[str] = set()
    for key in ("allowedProductNames",):
        for n in retrieval.get(key) or []:
            if n:
                names.add(str(n).strip())
    for p in retrieval.get("matchedPairs") or []:
        for k in ("ownProductName", "competitorProductName"):
            v = p.get(k)
            if v:
                names.add(str(v).strip())
    for p in retrieval.get("ownOnlyProducts") or []:
        v = p.get("productName")
        if v:
            names.add(str(v).strip())
    for p in retrieval.get("competitorOnlyProducts") or []:
        v = p.get("productName")
        if v:
            names.add(str(v).strip())
    return names


def fallback_compare_insight(retrieval: dict[str, Any]) -> dict[str, Any]:
    """DeepSeek 不可用时，基于规则预警与匹配结果生成简要解读。"""
    allowed = collect_allowed_names(retrieval)
    insights: list[dict[str, Any]] = []
    for alert in (retrieval.get("ruleAlerts") or [])[:3]:
        title = str(alert.get("title") or "对比预警")
        pname = title.replace("价格预警：", "").strip()
        if pname not in allowed:
            pname = next(iter(allowed), "未知商品")
        insights.append(
            {
                "productName": pname,
                "type": "price_risk",
                "summary": str(alert.get("content") or title)[:500],
                "evidenceIds": [],
            }
        )
    for pair in (retrieval.get("matchedPairs") or [])[:2]:
        if len(insights) >= 5:
            break
        pname = str(pair.get("ownProductName") or "").strip()
        if not pname or pname in {i["productName"] for i in insights}:
            continue
        comp_price = pair.get("competitorPrice")
        insights.append(
            {
                "productName": pname,
                "type": "neutral",
                "summary": f"已匹配竞品 SKU，竞品价约 {comp_price}（基于上传表格）",
                "evidenceIds": [str(pair.get("matchId") or "")],
            }
        )
    return {
        "insights": insights[:5],
        "disclaimer": "基于用户上传表格的规则对比（AI 服务暂不可用，已使用本地摘要）",
    }


async def run_compare_insight(retrieval: dict[str, Any]) -> dict[str, Any]:
    allowed = collect_allowed_names(retrieval)
    payload = {**retrieval, "allowedProductNames": sorted(allowed)}
    user_content = json.dumps(payload, ensure_ascii=False, indent=2)
    usage: dict[str, Any] = {}
    try:
        raw, usage = await call_deepseek(COMPARE_SYSTEM_PROMPT, user_content, json_mode=True)
        parsed = parse_json_response(raw)
        filtered = filter_insights(parsed, allowed)
    except Exception as e:
        if _deepseek_configured():
            raise RuntimeError(f"DeepSeek 调用失败: {e}") from e
        filtered = fallback_compare_insight(retrieval)
    return {
        "insights": filtered["insights"],
        "disclaimer": filtered["disclaimer"],
        "usage": {
            "prompt_tokens": usage.get("prompt_tokens", 0),
            "completion_tokens": usage.get("completion_tokens", 0),
        },
    }
