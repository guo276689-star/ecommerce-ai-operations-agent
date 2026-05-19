from langgraph.graph import END, START, StateGraph

from agents.nodes import insight_node, master_node, report_node, sales_node, user_node
from agents.state import AgentState


def _route_after_master(state: AgentState) -> str:
    intents = state.get("intents") or []
    if "sales" in intents:
        return "sales"
    if "user_behavior" in intents:
        return "user"
    if "insight" in intents:
        return "insight"
    return "report"


def _after_sales(state: AgentState) -> str:
    intents = state.get("intents") or []
    if "user_behavior" in intents:
        return "user"
    if "insight" in intents:
        return "insight"
    return "report"


def _after_user(state: AgentState) -> str:
    intents = state.get("intents") or []
    if "insight" in intents:
        return "insight"
    return "report"


def build_agent_graph():
    graph = StateGraph(AgentState)
    graph.add_node("master", master_node)
    graph.add_node("sales", sales_node)
    graph.add_node("user", user_node)
    graph.add_node("insight", insight_node)
    graph.add_node("report", report_node)

    graph.add_edge(START, "master")
    graph.add_conditional_edges("master", _route_after_master, {
        "sales": "sales",
        "user": "user",
        "insight": "insight",
        "report": "report",
    })
    graph.add_conditional_edges("sales", _after_sales, {
        "user": "user",
        "insight": "insight",
        "report": "report",
    })
    graph.add_conditional_edges("user", _after_user, {
        "insight": "insight",
        "report": "report",
    })
    graph.add_edge("insight", "report")
    graph.add_edge("report", END)

    return graph.compile()


_agent_graph = None


def get_agent_graph():
    global _agent_graph
    if _agent_graph is None:
        _agent_graph = build_agent_graph()
    return _agent_graph


async def run_agent_query(file_id: int, file_path: str, question: str) -> dict:
    initial: AgentState = {
        "user_query": question,
        "file_id": file_id,
        "file_path": file_path.replace("\\", "/"),
        "agent_results": {},
        "final_report": "",
    }
    graph = get_agent_graph()
    final_state = await graph.ainvoke(initial)

    agent_results = final_state.get("agent_results") or {}
    clean_results = {}
    for key, val in agent_results.items():
        if isinstance(val, dict):
            clean_results[key] = {k: v for k, v in val.items() if not str(k).startswith("_")}
        else:
            clean_results[key] = val

    user_metrics = agent_results.get("user_behavior", {}).get("_metrics", {})
    if not user_metrics:
        user_metrics = (final_state.get("data_summary") or {}).get("user_behavior", {})

    return {
        "fileId": file_id,
        "question": question,
        "intents": final_state.get("intents", []),
        "agentResults": clean_results,
        "userProfile": user_metrics,
        "finalReport": final_state.get("final_report", ""),
        "usage": final_state.get("total_usage", {}),
    }
