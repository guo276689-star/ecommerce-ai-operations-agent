import json

from agents.deepseek import call_deepseek, parse_json_response
from agents.metrics import build_data_summary, extract_sales_metrics, extract_user_metrics
from agents.prompts_agent import (
    INSIGHT_AGENT_PROMPT,
    MASTER_ROUTER_PROMPT,
    REPORT_AGENT_PROMPT,
    SALES_AGENT_PROMPT,
    USER_BEHAVIOR_PROMPT,
)
from agents.state import AgentState
from analyzer import load_dataframe


def _add_usage(state: AgentState, usage: dict) -> None:
    if not usage:
        return
    total = state.get("total_usage")
    if total is None:
        total = {"prompt_tokens": 0, "completion_tokens": 0, "total_tokens": 0}
        state["total_usage"] = total
    total["prompt_tokens"] = total.get("prompt_tokens", 0) + usage.get("prompt_tokens", 0)
    total["completion_tokens"] = total.get("completion_tokens", 0) + usage.get("completion_tokens", 0)
    total["total_tokens"] = total.get("total_tokens", 0) + usage.get("total_tokens", 0)


def _ensure_agent_results(state: AgentState) -> dict:
    if "agent_results" not in state or state["agent_results"] is None:
        state["agent_results"] = {}
    return state["agent_results"]


def _should_run(state: AgentState, name: str) -> bool:
    intents = state.get("intents") or ["sales", "user_behavior", "insight", "report"]
    return name in intents


async def master_node(state: AgentState) -> AgentState:
    query = state.get("user_query") or ""
    default_intents = ["sales", "user_behavior", "insight", "report"]

    try:
        raw, usage = await call_deepseek(
            MASTER_ROUTER_PROMPT,
            f"用户问题：{query}",
            json_mode=True,
        )
        _add_usage(state, usage)
        parsed = parse_json_response(raw)
        intents = parsed.get("intents") or default_intents
        valid = {"sales", "user_behavior", "insight", "report"}
        intents = [i for i in intents if i in valid] or default_intents
        state["intents"] = intents
        state["intent"] = ",".join(intents)
    except Exception:
        state["intents"] = default_intents
        state["intent"] = "sales,user_behavior,insight,report"

    file_path = state.get("file_path")
    if file_path:
        try:
            state["data_summary"] = build_data_summary(file_path)
        except Exception:
            state["data_summary"] = {}
    return state


async def sales_node(state: AgentState) -> AgentState:
    results = _ensure_agent_results(state)
    if not _should_run(state, "sales"):
        return state

    file_path = state.get("file_path", "")
    summary = state.get("data_summary") or {}
    metrics = summary.get("sales")
    if not metrics and file_path:
        df = load_dataframe(file_path)
        metrics = extract_sales_metrics(df)

    try:
        raw, usage = await call_deepseek(
            SALES_AGENT_PROMPT,
            json.dumps(metrics, ensure_ascii=False),
            json_mode=True,
        )
        _add_usage(state, usage)
        results["sales"] = parse_json_response(raw)
    except Exception:
        conv = metrics.get("conversion_rate", 0) if metrics else 0
        results["sales"] = {
            "trend": "平稳",
            "trend_reason": "数据量有限，趋势不明显",
            "conversion_alert": conv < 0.03,
            "conversion_note": f"当前转化率 {conv:.2%}",
            "price_alert": False,
            "price_note": "客单价未见明显异常",
            "suggestions": ["持续监控近7日销量", "优化高转化商品曝光", "关注大促前后波动"],
        }
    results["sales"]["_metrics"] = metrics
    return state


async def user_node(state: AgentState) -> AgentState:
    results = _ensure_agent_results(state)
    if not _should_run(state, "user_behavior"):
        return state

    file_path = state.get("file_path", "")
    summary = state.get("data_summary") or {}
    metrics = summary.get("user_behavior")
    if not metrics and file_path:
        df = load_dataframe(file_path)
        metrics = extract_user_metrics(df)

    try:
        raw, usage = await call_deepseek(
            USER_BEHAVIOR_PROMPT,
            json.dumps(metrics, ensure_ascii=False),
            json_mode=True,
        )
        _add_usage(state, usage)
        results["user_behavior"] = parse_json_response(raw)
    except Exception:
        retention = metrics.get("retention_rate", 0) if metrics else 0
        churn_rate = metrics.get("churn_rate", 0) if metrics else 0
        results["user_behavior"] = {
            "health_score": max(40, min(95, int(70 + retention * 30 - churn_rate * 50))),
            "churn_alert": churn_rate > 0.15,
            "retention_rate": retention,
            "retention_note": f"复购率约 {retention:.1%}",
            "churn_note": f"约 {metrics.get('churn_users', 0)} 位用户超过30天未购买" if metrics else "",
            "high_value_ratio": 0.2,
            "suggestions": ["对高价值用户推送专属权益", "针对流失用户发放召回券"],
        }
    results["user_behavior"]["_metrics"] = metrics
    return state


def _rule_based_insights(sales: dict, user: dict, sales_metrics: dict, user_metrics: dict) -> dict:
    alerts = []
    sales_m = sales_metrics or {}
    user_m = user_metrics or {}

    for item in sales_m.get("product_mom_drop", []):
        alerts.append(
            {
                "level": "high",
                "type": "product_sales_drop",
                "message": f"商品「{item['product']}」销量环比下降 {abs(item['change_pct'])}%",
            }
        )

    churn_rate = user_m.get("churn_rate", 0)
    if churn_rate > 0.15:
        alerts.append(
            {
                "level": "high",
                "type": "churn",
                "message": f"用户流失率 {churn_rate:.1%}，超过15%预警线",
            }
        )

    conv = sales_m.get("conversion_rate", 0)
    if conv < 0.01:
        alerts.append(
            {
                "level": "high",
                "type": "conversion",
                "message": f"转化率 {conv:.2%} 低于1%警戒线",
            }
        )
    elif sales.get("conversion_alert"):
        alerts.append(
            {
                "level": "medium",
                "type": "conversion",
                "message": sales.get("conversion_note", "转化率偏低"),
            }
        )

    if user.get("churn_alert"):
        alerts.append(
            {
                "level": "medium",
                "type": "churn",
                "message": user.get("churn_note", "存在流失风险"),
            }
        )

    priority = [a["message"] for a in alerts[:3]]
    if not priority:
        priority = ["本期未发现高优先级异常，建议持续监控销量与复购"]

    return {
        "alerts": alerts,
        "root_cause": "；".join(priority[:2]) if alerts else "整体指标平稳",
        "priority_issues": priority,
    }


async def insight_node(state: AgentState) -> AgentState:
    results = _ensure_agent_results(state)
    if not _should_run(state, "insight"):
        return state

    sales = results.get("sales", {})
    user = results.get("user_behavior", {})
    sales_metrics = sales.get("_metrics", {})
    user_metrics = user.get("_metrics", {})
    rule_result = _rule_based_insights(sales, user, sales_metrics, user_metrics)

    payload = {
        "sales_analysis": {k: v for k, v in sales.items() if not k.startswith("_")},
        "user_behavior_analysis": {k: v for k, v in user.items() if not k.startswith("_")},
        "rule_hints": rule_result,
    }

    try:
        raw, usage = await call_deepseek(
            INSIGHT_AGENT_PROMPT,
            json.dumps(payload, ensure_ascii=False),
            json_mode=True,
        )
        _add_usage(state, usage)
        ai_result = parse_json_response(raw)
        merged_alerts = {a["message"]: a for a in rule_result.get("alerts", [])}
        for a in ai_result.get("alerts", []):
            if isinstance(a, dict) and a.get("message"):
                merged_alerts[a["message"]] = a
        ai_result["alerts"] = list(merged_alerts.values()) or rule_result["alerts"]
        if not ai_result.get("priority_issues"):
            ai_result["priority_issues"] = rule_result["priority_issues"]
        results["insights"] = ai_result
    except Exception:
        results["insights"] = rule_result

    return state


async def report_node(state: AgentState) -> AgentState:
    results = _ensure_agent_results(state)
    if not _should_run(state, "report"):
        state["final_report"] = state.get("final_report") or ""
        return state

    payload = {
        "user_query": state.get("user_query"),
        "agent_results": {
            k: {kk: vv for kk, vv in v.items() if not str(kk).startswith("_")}
            for k, v in results.items()
        },
    }

    try:
        content, usage = await call_deepseek(
            REPORT_AGENT_PROMPT,
            json.dumps(payload, ensure_ascii=False),
            json_mode=False,
        )
        _add_usage(state, usage)
        state["final_report"] = content
    except Exception:
        sales = results.get("sales", {})
        user = results.get("user_behavior", {})
        insights = results.get("insights", {})
        state["final_report"] = (
            f"## 分析结论\n"
            f"销量趋势：{sales.get('trend', '未知')}。{sales.get('trend_reason', '')}\n\n"
            f"## 用户画像\n"
            f"健康度 {user.get('health_score', 'N/A')}，复购率 {user.get('retention_rate', user.get('_metrics', {}).get('retention_rate', 'N/A'))}\n\n"
            f"## 优先问题\n"
            + "\n".join(f"- {p}" for p in insights.get("priority_issues", []))
        )
    return state
