from typing import Any, TypedDict


class AgentState(TypedDict, total=False):
    user_query: str
    file_id: int
    file_path: str
    data_summary: dict[str, Any]
    intent: str
    intents: list[str]
    agent_results: dict[str, Any]
    final_report: str
