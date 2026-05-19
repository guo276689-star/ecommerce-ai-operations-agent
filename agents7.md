# AI 电商运营分析 Agent — 第七阶段（运营工作台 + 竞品分析模块）

> 在 **agents6.md** 基础上：**店铺档案**、**自营/竞品完全分流**、**7 天工作台**、**竞品分析独立页**（双折线 GMV + 对比报告 + 竞品 Agent）。  
> **开发顺序：先写测试 → 跑红 → 再改实现 → 跑绿。**

## 项目定位

| 模块 | 路由 | 说明 |
|------|------|------|
| **数据分析** | `/dashboard/upload` → `/analysis/:fileId` | **仅**自营 `OWN_ORDERS`，订单 CSV |
| **竞品分析** | `/dashboard/compare` | 竞品 CSV、对比报告、双折线、竞品 Agent，**不进分析页** |
| **我的店铺** | `/dashboard/shops` | 自营可直接建；**竞品须带 CSV 才能创建** |
| **运营工作台** | `/dashboard` | 7 天自营 GMV/销量、信号、消息 |

**不做**：平台爬虫、7×24 外部监控。

---

## 第七阶段 B：自营 vs 竞品完全分离（当前实现）

### 产品规则（勿改回混用）

| 数据类型 | `data_kind` | 上传入口 | 允许 API | 禁止 API |
|----------|-------------|----------|----------|----------|
| 自营订单 | `OWN_ORDERS` | `/dashboard/upload` | `/api/analysis/*`、`/api/report/*`、工作台 trends | — |
| 竞品快照 | `COMPETITOR_SNAPSHOT` | `/dashboard/compare` 或 建竞品店时 | `/api/compare/*` | `/api/analysis/*`、`/api/report/*` |

**竞品 CSV 规范**（`competitor_importer.validate_competitor_file`）：

- 必填列：**商品名、价格、快照日期**（支持别名，见 `competitor_importer.py`）
- 可选：销量、排名/备注
- 模板：`sample-data/competitor_sample.csv`

**自营订单 CSV 规范**：沿用 `analyzer.py` `COLUMN_ALIASES`（订单号、金额、销量、下单时间、商品名等）。

### 用户路径

```
【自营】
  我的店铺(OWN) → 数据分析上传 orders_sample.csv
  → POST /api/file/upload（仅 shopId，固定 OWN_ORDERS）
  → /analysis/:fileId

【竞品】
  我的店铺 → 新建竞品档案 + 必传竞品 CSV
  → POST /api/shops/competitor（multipart）
  → 跳转 /dashboard/compare

  竞品分析页 → 选自营店 + 竞品档案
  → 上传/更新竞品 CSV：POST /api/compare/upload
  → 生成完整报告：POST /api/compare/report（12 积分）
  → 竞品 Agent 问答：POST /api/compare/agent-query（AGENT_QUERY 积分）
```

---

## 目录结构（第七阶段）

```
backend/
  shop/ShopProfileType.java, DataKind.java
  entity/ShopProfile, WorkbenchSignal, UserNotification
  util/CompareMatchUtil.java, CompareInsightValidator.java
  service/
    ShopProfileService      # create 禁止 JSON 建竞品；insertCompetitorShop
    FileService             # upload 仅 OWN；uploadCompetitorSnapshot；createCompetitorShopWithCsv
    CompareService          # executeCompare / runFullReport / buildDualTrends / agentQuery
    WorkbenchService, CompetitorSyncService（含 validateCompetitorFile）
  controller/
    ShopController          # POST /api/shops/competitor
    CompareController       # upload, run, report, agent-query
    WorkbenchController
  service/AnalysisService.java, ReportService.java  # COMPETITOR_SNAPSHOT → 400

ai-service/  （health version 建议 2.3.0）
  competitor_importer.py   # validate_competitor_file + import
  compare_insight.py
  compare_report.py          # Markdown 报告 + compare_agent_query
  compare_match.py
  main.py                    # /competitor/validate, /compare/report, /compare/agent-query

frontend/
  views/CompetitorAnalysisPage.vue   # 路由 /dashboard/compare（替代旧 ComparePage）
  views/UploadPage.vue             # 仅自营，无竞品选项
  views/ShopsPage.vue              # 竞品创建必传 CSV
  views/HomeDashboard.vue
  api/compare.js, shops.js, workbench.js
  # 遗留可删：views/ComparePage.vue（路由已不用）

sample-data/competitor_sample.csv
```

---

## 数据库（schema.sql 增量）

| 表/列 | 说明 |
|-------|------|
| `shop_profiles` | `OWN` / `COMPETITOR` |
| `uploaded_files.shop_id`, `data_kind` | |
| `competitor_items` | 竞品快照行 |
| `workbench_signals`, `user_notifications` | |

---

## API 一览（C 端 JWT）

### 店铺

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/shops` | `?type=OWN\|COMPETITOR` |
| POST | `/api/shops` | **仅** `profileType=OWN`；竞品禁止 JSON 创建 |
| POST | `/api/shops/competitor` | multipart：`name`, `platform?`, `note?`, **`file`**（竞品 CSV） |
| PUT/DELETE | `/api/shops/{id}` | 同前 |

注册时 `ensureDefaultOwnShop` →「我的店铺」。

### 上传（自营专用）

`POST /api/file/upload`

- **必填**：`shopId`、`file`
- **固定** `data_kind=OWN_ORDERS`（不再接受 `dataKind` 参数）
- 若误传竞品逻辑：400「竞品 CSV 请在竞品分析模块上传」

### 竞品分析

| 方法 | 路径 | 积分 | 说明 |
|------|------|------|------|
| POST | `/api/compare/upload` | 0 | `shopId`+`file`，校验列名后入库 `competitor_items` |
| POST | `/api/compare/run` | 12 | 规则匹配 + `/compare/insight` |
| POST | `/api/compare/report` | 12 | 含 `run` 结果 + **dualTrends** + **reportMarkdown** |
| POST | `/api/compare/agent-query` | 25 | body: `{ ownShopId, competitorShopId, question }` |

`CompareService`：`runCompare` / `runFullReport` 均 `@CreditCheck(COMPARE_INSIGHT)`；内部 `executeCompare` 无注解防重复扣费。`agentQuery` 使用 `AGENT_QUERY`。

**`runFullReport` 返回字段**：

- `matchedPairs`, `insights`, `ruleAlerts`, `disclaimer`
- `dualTrends`: `{ dates[], ownGmv[], competitorGmv[], ownLabel, competitorLabel }`
  - 自营：按日 `SUM(orders.amount)`
  - 竞品：按 `snapshot_date` 估算 `SUM(price * sales_est)`
- `reportMarkdown`: DeepSeek 生成的 Markdown

### 工作台

| 方法 | 路径 |
|------|------|
| GET | `/api/workbench/overview` |
| GET | `/api/workbench/trends` |
| GET | `/api/workbench/signals` |
| GET | `/api/workbench/notifications` |

### Python AI（`AI_SERVICE_URL`）

| 方法 | 路径 |
|------|------|
| POST | `/competitor/validate` | body: `{ filePath }` |
| POST | `/competitor/import` | |
| POST | `/compare/insight` | |
| POST | `/compare/report` | |
| POST | `/compare/agent-query` | body: `{ retrieval, question }` |

`GET /health` 应含以上端点，`version` ≥ `2.3.0`。

---

## 后端硬拦截（勿删除）

| 类 | 方法 | 行为 |
|----|------|------|
| `AnalysisService` | `runAnalysis()` / `getResult()` | `COMPETITOR_SNAPSHOT` → 400 |
| `ReportService` | `generate()` | `COMPETITOR_SNAPSHOT` → 400 |
| `FileService` | `upload()` | 拒绝 `COMPETITOR_SNAPSHOT` |
| `ShopProfileService` | `create()` | `COMPETITOR` → 400，引导 `/api/shops/competitor` |

---

## 积分（`application.yml`）

| key | 默认 | 用途 |
|-----|------|------|
| `compare_insight` | 12 | `/compare/run`、`/compare/report` |
| `agent_query` | 25 | `/compare/agent-query` |
| 竞品上传 | 0 | |

`BillingPage` 已展示 `compare_insight` 说明；可补充 `agent_query` 用于竞品问答。

---

## 关键代码约定

- Java 调 AI：**必须** `AiServiceClient.postJson` + DTO。
- 竞品上传前：`CompetitorSyncService.validateCompetitorFile` → `/competitor/validate`。
- 建竞品店失败：`createCompetitorShopWithCsv` 会 `delete` 刚插入的 shop（回滚）。
- `CompareInsightValidator` / `filter_insights`：反幻觉。
- `ReportController` 路由顺序、`AiServiceClient` 路径 `replace('\\', '/')` 等同 agents5/6。

---

## 测试

```powershell
cd ai-service
pytest tests/ -q

cd backend
mvn test
# 重点：CompareMatchUtilTest, CompareInsightValidatorTest,
#       ShopProfileServiceTest, FileUploadWebMvcTest, CompareApiWebMvcTest
```

`FileUploadWebMvcTest`：`/api/file/upload` 仅需 `shopId`，无 `dataKind`。  
`CompareApiWebMvcTest`：`CompareController(compareService, fileService)`。

---

## 已踩坑（勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 竞品 CSV 进分析页 GMV 空 | 列名不匹配 `/analyze` | Analysis/Report 400；竞品只走 compare |
| 点上传竞品跳到 `/analysis` | 旧 UploadPage 统一上传 | 已拆：Upload 仅 OWN；竞品在 CompetitorAnalysisPage |
| 竞品分析页点上传去数据分析 | ComparePage 按钮 `router.push('/dashboard/upload')` | 已改为本页 `POST /api/compare/upload` |
| JSON 建竞品无 CSV | 旧 `POST /api/shops` | COMPETITOR 禁止，须 `/api/shops/competitor` |
| 对比 502 | ai-service 未启或旧版 | 重启，health 含 `/compare/report` |
| 管理员 401 | BCrypt 与 `.env` 不一致 | `ADMIN_BOOTSTRAP_SYNC_PASSWORD=true` 或 `reset_admin_password.py` |
| 工作台最新文件是竞品点分析 400 | `DashboardService` 未过滤 `data_kind` | **待做**：`latestFileId` 仅 `OWN_ORDERS` |

---

## 阶段检验清单

### 已完成

- [x] 店铺档案 + 注册默认自营店
- [x] 自营上传强制 `shopId`，禁止竞品走 `/api/file/upload`
- [x] 竞品建店必须 CSV（`/api/shops/competitor`）
- [x] 竞品分析独立页 `CompetitorAnalysisPage.vue`
- [x] `/api/compare/upload|report|agent-query`
- [x] 双折线 `dualTrends`（自营 GMV vs 竞品估算 GMV）
- [x] Analysis/Report 对竞品 400
- [x] `competitor/validate` 列名校验
- [x] BillingPage 竞品对比 12 积分说明

### 待办（下一会话）

- [ ] **重启** backend + ai-service + frontend，验收完整链路
- [ ] `DashboardService.getOverview`：`latestFileId` 仅最近 `OWN_ORDERS` 文件
- [ ] 删除遗留 `frontend/src/views/ComparePage.vue`
- [ ] `public/` 或前端提供竞品 CSV 模板下载链接
- [ ] `mvn test` 全绿确认；`CompareApiWebMvcTest` 已补 `fileService` mock
- [ ] 可选：`compare_compare_reports` 表持久化报告历史
- [ ] 更新 `BillingPage`：区分 report(12) 与 agent-query(25)

---

## 本地启动

```powershell
# PostgreSQL :5432、Redis :6379
cd ai-service && python -m uvicorn main:app --host 0.0.0.0 --port 8000
cd backend && mvn spring-boot:run
cd frontend && npm run dev
```

验收：

1. http://localhost:5173/dashboard/upload — 无「竞品快照」选项  
2. http://localhost:5173/dashboard/shops — 建竞品须选 CSV  
3. http://localhost:5173/dashboard/compare — 上传竞品 → 生成报告 → 双折线 + Agent  

---

## 相关文档

| 文档 | 说明 |
|------|------|
| `agents6.md` | 监管后台 |
| `agents7.md` | 本文件 |
| `.env.example` | `BILLING_COMPARE_INSIGHT_COST`、`ADMIN_BOOTSTRAP_*` |

---

*最后更新：第七阶段 B — 竞品分析独立模块、API 分流、CompetitorAnalysisPage、compare/report 双折线（待重启验收与 Dashboard 小修）。*
