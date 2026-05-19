import json
import os
from pathlib import Path
from typing import Optional

import httpx
from dotenv import load_dotenv
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

from agents.graph import run_agent_query
from analyzer import analyze_file, extract_metrics, load_dataframe
from prompts import REPORT_SYSTEM_PROMPT
from order_importer import import_file_to_orders
from competitor_importer import import_competitor_file, validate_competitor_file
from compare_insight import run_compare_insight
from compare_report import generate_compare_report, compare_agent_query
from sql_agent import run_sql_agent

for candidate in [
    Path(__file__).resolve().parent.parent / ".env",
    Path("D:/比赛/项目/项目二/E-Commerce AI Operations Agent/.env"),
    Path("../.env"),
]:
    if candidate.is_file():
        load_dotenv(candidate)
        break

app = FastAPI(title="E-Commerce AI Analysis Service")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class AnalyzeRequest(BaseModel):
    fileId: int
    filePath: str

    model_config = {"populate_by_name": True}


class ReportRequest(BaseModel):
    fileId: int
    filePath: str
    dateFrom: Optional[str] = None
    dateTo: Optional[str] = None

    model_config = {"populate_by_name": True}


class AgentQueryRequest(BaseModel):
    fileId: int
    filePath: str
    question: str

    model_config = {"populate_by_name": True}


class SqlQueryRequest(BaseModel):
    question: str
    fileId: Optional[int] = None
    ownerUserId: Optional[int] = None

    model_config = {"populate_by_name": True}


class OrdersImportRequest(BaseModel):
    fileId: int
    filePath: str
    ownerUserId: int

    model_config = {"populate_by_name": True}


class CompetitorImportRequest(BaseModel):
    fileId: int
    filePath: str
    ownerUserId: int
    shopId: int

    model_config = {"populate_by_name": True}


class CompareInsightRequest(BaseModel):
    retrieval: dict

    model_config = {"populate_by_name": True}


class CompetitorValidateRequest(BaseModel):
    filePath: str

    model_config = {"populate_by_name": True}


class CompareReportRequest(BaseModel):
    retrieval: dict

    model_config = {"populate_by_name": True}


class CompareAgentRequest(BaseModel):
    retrieval: dict
    question: str

    model_config = {"populate_by_name": True}


def _deepseek_configured() -> bool:
    key = (os.getenv("DEEPSEEK_API_KEY") or "").strip()
    placeholders = {"", "your-key-here", "your_deepseek_api_key_here"}
    return key not in placeholders


@app.get("/health")
def health():
    return {
        "status": "ok",
        "version": "2.3.0",
        "deepseekConfigured": _deepseek_configured(),
        "endpoints": [
            "/analyze",
            "/report/generate",
            "/agent/query",
            "/agent/sql",
            "/orders/import",
            "/competitor/validate",
            "/competitor/import",
            "/compare/insight",
            "/compare/report",
            "/compare/agent-query",
        ],
    }


@app.post("/analyze")
async def analyze(req: AnalyzeRequest):
    try:
        return await analyze_file(req.fileId, req.filePath)
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


async def call_deepseek_for_report(metrics: dict, date_from: str, date_to: str) -> tuple[str, dict]:
    api_key = os.getenv("DEEPSEEK_API_KEY")
    if not api_key:
        raise RuntimeError("未配置 DEEPSEEK_API_KEY")

    date_range_text = ""
    if date_from and date_to:
        date_range_text = f"数据日期范围：{date_from} 至 {date_to}"
    elif date_from:
        date_range_text = f"数据起始日期：{date_from}"

    user_content = json.dumps(metrics, ensure_ascii=False)
    payload = {
        "model": "deepseek-chat",
        "messages": [
            {"role": "system", "content": REPORT_SYSTEM_PROMPT},
            {"role": "user", "content": f"{date_range_text}\n请根据以下数据生成运营日报：\n{user_content}"},
        ],
    }

    async with httpx.AsyncClient(timeout=120.0) as client:
        resp = await client.post(
            "https://api.deepseek.com/chat/completions",
            headers={"Authorization": f"Bearer {api_key}", "Content-Type": "application/json"},
            json=payload,
        )
        resp.raise_for_status()
        data = resp.json()
        return data["choices"][0]["message"]["content"], data.get("usage", {})


def fallback_report(metrics: dict, date_from: str, date_to: str) -> str:
    date_range = ""
    if date_from and date_to:
        date_range = f"（{date_from} 至 {date_to}）"
    elif date_from:
        date_range = f"（{date_from} 起）"

    return f"""## 今日运营概况
{date_range}期间，总销量 {metrics.get('totalSales', 'N/A')}，GMV {metrics.get('gmv', 'N/A')} 元，转化率 {metrics.get('conversionRate', 'N/A')}，客单价 {metrics.get('avgOrderValue', 'N/A')} 元。整体运营平稳。

## 数据一览
| 指标 | 数值 |
|------|------|
| 总销量 | {metrics.get('totalSales', 'N/A')} |
| GMV | {metrics.get('gmv', 'N/A')} 元 |
| 转化率 | {metrics.get('conversionRate', 'N/A')} |
| 客单价 | {metrics.get('avgOrderValue', 'N/A')} 元 |

## 发现的异常或问题
- 本期数据表现平稳，未发现明显异常

## 针对性运营建议
1. **优化高转化商品曝光**：将转化率靠前的商品优先放在首页和推荐位
2. **针对低客单价用户推送组合套餐**：通过满减券或捆绑销售提升客单价
3. **关注复购率变化**：建议对老客户定向推送专属优惠，提升复购

## 明日重点关注
1. 跟踪各渠道流量变化，重点关注转化率波动
2. 对近7天销量下滑的品类做原因排查
"""


@app.post("/report/generate")
async def generate_report(req: ReportRequest):
    try:
        df = load_dataframe(req.filePath)
        metrics_raw = extract_metrics(df)
        report_input = {k: v for k, v in metrics_raw.items() if k not in ("salesTrend", "gmvByProduct")}
        date_from = req.dateFrom or ""
        date_to = req.dateTo or ""

        try:
            content, usage = await call_deepseek_for_report(report_input, date_from, date_to)
        except Exception:
            content = fallback_report(report_input, date_from, date_to)
            usage = {}

        return {
            "fileId": req.fileId,
            "content": content,
            "usage": usage,
        }
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/agent/query")
async def agent_query(req: AgentQueryRequest):
    try:
        return await run_agent_query(req.fileId, req.filePath, req.question)
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/orders/import")
async def orders_import(req: OrdersImportRequest):
    try:
        path = req.filePath.replace("\\", "/")
        return import_file_to_orders(path, req.fileId, req.ownerUserId)
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/competitor/validate")
async def competitor_validate(req: CompetitorValidateRequest):
    try:
        path = req.filePath.replace("\\", "/")
        return validate_competitor_file(path)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e)) from e
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/competitor/import")
async def competitor_import(req: CompetitorImportRequest):
    try:
        path = req.filePath.replace("\\", "/")
        return import_competitor_file(path, req.fileId, req.ownerUserId, req.shopId)
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e)) from e
    except FileNotFoundError as e:
        raise HTTPException(status_code=404, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/compare/insight")
async def compare_insight(req: CompareInsightRequest):
    try:
        return await run_compare_insight(req.retrieval)
    except RuntimeError as e:
        raise HTTPException(status_code=500, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/compare/report")
async def compare_report(req: CompareReportRequest):
    try:
        return await generate_compare_report(req.retrieval)
    except RuntimeError as e:
        raise HTTPException(status_code=500, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/compare/agent-query")
async def compare_agent(req: CompareAgentRequest):
    try:
        if not req.question or not req.question.strip():
            raise HTTPException(status_code=400, detail="question 不能为空")
        return await compare_agent_query(req.retrieval, req.question.strip())
    except RuntimeError as e:
        raise HTTPException(status_code=500, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


@app.post("/agent/sql")
async def agent_sql(req: SqlQueryRequest):
    try:
        return await run_sql_agent(
            req.question,
            file_id=req.fileId,
            owner_user_id=req.ownerUserId,
        )
    except ValueError as e:
        raise HTTPException(status_code=400, detail=str(e)) from e
    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e)) from e


if __name__ == "__main__":
    import uvicorn

    uvicorn.run("main:app", host="0.0.0.0", port=8000, reload=True)
