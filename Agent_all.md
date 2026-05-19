# AI 电商运营分析 Agent — 全阶段总览（Agent_all）

> **新会话首选本文档** + `.env.example`。汇总 `AGENTS.md`（MVP）～`agents7.md`（第七阶段）及近期维护改动，勿重复搭建架构或排查已解决问题。  
> 分阶段细节仍可查阅各 `agentsN.md`；本文侧重**当前全貌**与**必须遵守的约定**。

---

## 1. 如何使用本文档

| 场景 | 建议阅读 |
|------|----------|
| 新功能 / 修 Bug | 本文 §3～§9 + 对应阶段小节 |
| 竞品 / 店铺 / 工作台 | §7 第七阶段（含 7B 最新规则） |
| 积分 / 支付 | §6 第五阶段 |
| 监管后台 | §6 第六阶段 |
| 多 Agent / SQL | §4 第二阶段 |

**推荐开场白：**

```
继续维护 E-Commerce AI Operations Agent（D 盘，全阶段）。
请先读 @Agent_all.md 和 @.env.example，
确认 backend:8080、frontend:5173、ai-service:8000（health version≥2.3.0、deepseekConfigured:true）。
改 .env 后须重启 backend；改 DEEPSEEK_API_KEY 后须重启 ai-service。
我的需求是：________
不要重做登录/积分/监管/自营竞品分流/对比前置条件 等主流程，除非我明确要求。
```

---

## 2. 项目定位（阶段矩阵）

| 阶段 | 文档 | 核心能力 |
|------|------|----------|
| **一 MVP** | `AGENTS.md` | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **二** | `agents2.md` | LangGraph 多 Agent、用户画像、Insight、SQL Agent、Redis 缓存、`orders` 入库 |
| **三** | `agents3.md` | 免费/Pro 套餐、Dashboard、历史报告、PDF、Pro 自动日报、行级多租户 |
| **四** | `agents4.md` | 事务、密码强度、限流、忘记密码、Swagger、Actuator、异步 AI 任务 |
| **五** | `agents5.md` | 积分钱包、按次扣费、微信 Native 扫码、Token 日志、账单页 |
| **六** | `agents6.md` | 监管后台、卡密兑换、UI 主题（`theme.css`） |
| **七 / 7B** | `agents7.md` | 店铺档案、自营/竞品分流、运营工作台、竞品分析独立页、对比前置条件 |

**当前产品模块（C 端）：**

| 模块 | 路由 | 数据类型 |
|------|------|----------|
| 运营工作台 | `/dashboard` | 自营 `orders` 趋势 |
| 数据分析 | `/dashboard/upload` → `/analysis/:fileId` | `OWN_ORDERS` |
| 竞品分析 | `/dashboard/compare` | `COMPETITOR_SNAPSHOT` |
| 我的店铺 | `/dashboard/shops` | 自营 / 竞品档案 |
| 历史报告 | `/dashboard/reports` | 手动 + 自动日报 |
| 积分中心 | `/dashboard/billing` | 充值 / 卡密 |
| 监管台 | `/admin/*` | `role=ADMIN` |

**不做：** 平台爬虫、7×24 外部监控。

---

## 3. 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue3、Vite、Element Plus、ECharts、Axios、`qrcode` |
| 后端 | Spring Boot 3.2、MyBatis Plus、JWT、BCrypt、PostgreSQL、Redis、AOP、iText7、springdoc、Actuator、微信 APIv3 |
| AI | FastAPI、Pandas、LangGraph、DeepSeek、SQLAlchemy |
| 部署数据 | PostgreSQL :5432、Redis :6379；上传与数据根在 **D 盘** |

---

## 4. 环境与启动

### 4.1 路径（D 盘）

| 项 | 路径 |
|----|------|
| 项目根 | `D:/比赛/项目/项目二/E-Commerce AI Operations Agent` |
| 数据根 | `D:/ecommerce-agent-data` |
| 上传 | `D:/ecommerce-agent-data/uploads/{userId}/` |
| 配置 | 复制 `.env.example` → `.env` |

- 后端：`DotenvLoader` 在 `EcommerceAgentApplication.main` 加载根目录 `.env`
- AI 服务：启动时尝试加载项目根 `.env`（含 `DB_*`、`DEEPSEEK_API_KEY`）

### 4.2 `.env` 关键项

| 变量 | 用途 |
|------|------|
| `DEEPSEEK_API_KEY` | **仅 ai-service 使用**；改后必须重启 ai-service |
| `AI_SERVICE_URL` | 后端调 AI，默认 `http://localhost:8000` |
| `UPLOAD_DIR` | 上传目录 |
| `MAIL_*` | 忘记密码、Pro 日报；改后重启 backend |
| `WECHAT_*` / `BILLING_*` | 微信支付、积分、mock 支付 |
| `ADMIN_BOOTSTRAP_*` | 监管管理员创建/密码同步 |
| `BILLING_COMPARE_INSIGHT_COST` | 竞品对比积分（默认 12） |

### 4.3 启动顺序

```powershell
# 1. PostgreSQL :5432、Redis :6379（可用 docker-compose up -d）

# 2. AI 服务（须先于分析/报告/竞品对比）
cd ai-service
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
# 验证: http://localhost:8000/health
# 应含: version≥2.3.0, deepseekConfigured:true, 含 /compare/report 等

# 3. 后端
cd backend
mvn spring-boot:run

# 4. 前端
cd frontend
npm install
npm run dev
# http://localhost:5173
```

**释放端口：**

```powershell
Get-NetTCPConnection -LocalPort 8080,5173,8000 -ErrorAction SilentlyContinue |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
```

**改 `.env` 后：** 保存文件 → 重启 **backend**；若改 `DEEPSEEK_API_KEY` → 额外重启 **ai-service**。

---

## 5. 目录结构（当前）

```
E-Commerce AI Operations Agent/
├── backend/                    # :8080  com.ecommerce.agent
│   ├── admin/                  # 监管 API
│   ├── billing/                # 积分、微信
│   ├── credit/                 # @CreditCheck
│   ├── shop/                   # DataKind, ShopProfileType
│   ├── client/AiServiceClient.java
│   ├── service/
│   │   ├── CompareService.java
│   │   ├── ShopProfileService.java
│   │   ├── WorkbenchService.java
│   │   ├── DashboardService.java
│   │   ├── AnalysisService.java, ReportService.java
│   │   └── ...
│   └── resources/schema.sql
├── frontend/                   # :5173
│   ├── public/competitor_template.csv
│   ├── src/views/
│   │   ├── CompetitorAnalysisPage.vue   # /dashboard/compare
│   │   ├── UploadPage.vue, ShopsPage.vue, HomeDashboard.vue
│   │   ├── BillingPage.vue, Analysis.vue
│   │   └── admin/*
│   └── src/api/compare.js, shops.js, workbench.js, billing.js
├── ai-service/                   # :8000
│   ├── main.py
│   ├── analyzer.py, order_importer.py, sql_agent.py
│   ├── competitor_importer.py  # 自动整理竞品 CSV
│   ├── compare_insight.py, compare_report.py
│   └── agents/                 # LangGraph
├── sample-data/
│   ├── orders_sample.csv       # 自营示例（日期宜为近 7 天）
│   └── competitor_sample.csv
├── Agent_all.md                # 本文件（总览）
├── AGENTS.md … agents7.md      # 分阶段文档
├── .env / .env.example
└── docker-compose.yml
```

---

## 6. 数据库要点（PostgreSQL `ecommerce_agent`）

| 表/列 | 说明 |
|-------|------|
| `users` | 含 `role`(USER/ADMIN)、`status` |
| `uploaded_files` | `shop_id`、`data_kind`（`OWN_ORDERS` / `COMPETITOR_SNAPSHOT`） |
| `analysis_results` | 按 `file_id`；**自营分析完成**才有记录 |
| `reports` / `daily_reports` | 手动 / Pro 自动日报 |
| `orders` | SQL Agent；`file_id`、`owner_user_id` |
| `shop_profiles` | `OWN` / `COMPETITOR` |
| `competitor_items` | 竞品快照行 |
| `workbench_signals`, `user_notifications` | 工作台 |
| `user_plan`, `user_wallet`, `credit_ledger` | 套餐与积分 |
| `payment_orders`, `plan_products`, `ai_usage_logs` | 支付与 Token |
| `credit_redemption_codes`, `admin_audit_logs` | 卡密与审计 |

表结构：`backend/src/main/resources/schema.sql`，启动时 `DatabaseInitializer` 幂等执行。

---

## 7. 第七阶段（运营工作台 + 竞品）— 当前重点

### 7.1 自营 vs 竞品分流（勿改回混用）

| 数据类型 | `data_kind` | 上传入口 | 允许 API | 禁止 |
|----------|-------------|----------|----------|------|
| 自营订单 | `OWN_ORDERS` | `/dashboard/upload` | `/api/analysis/*`、`/api/report/*`、工作台 trends | — |
| 竞品快照 | `COMPETITOR_SNAPSHOT` | `/dashboard/compare` 或建竞品店 | `/api/compare/*` | analysis/report |

### 7.2 推荐用户路径

```
【自营】
  我的店铺 → 数据分析 → 上传 orders_sample.csv
  → POST /api/file/upload（shopId，固定 OWN_ORDERS）
  → /analysis/:fileId（完成 AI 分析）

【竞品】（须先完成上一步自营分析）
  我的店铺 → 新建竞品档案 + CSV（可格式不严格）
  → POST /api/shops/competitor → /dashboard/compare
  竞品分析页 → 整理格式并更新竞品 CSV
  → POST /api/compare/report（12 积分）
  → POST /api/compare/agent-query（25 积分）
```

### 7.3 竞品分析前置条件（近期新增）

- **规则：** 所选自营店铺须至少有一份 `OWN_ORDERS` 文件已完成 AI 分析（`analysis_results` 有记录）。
- **API：** `GET /api/compare/readiness?ownShopId=`
- **拦截：** `/api/compare/run`、`/report`、`/agent-query` 未满足时 **400**。
- **前端：** `CompetitorAnalysisPage` 黄条提示 + 禁用生成报告/Agent；可跳转上传或分析页。
- **竞品 CSV 上传**（`/api/compare/upload`）**不**受此限制。

### 7.4 竞品 CSV 自动整理（7B）

- 上传时 **自动映射列名** 为标准：`商品名, 价格, 销量, 排名, 快照日期`
- 缺价格/日期/销量用合理默认值，**不要求用户按模板重传**
- 建竞品店时 CSV 可宽松；整理入库在 **import** 阶段完成
- 模板下载：`/competitor_template.csv`（`frontend/public/`）

### 7.5 店铺删除

- 删除竞品/自营档案（非默认「我的店铺」）时 **级联删除**：上传记录、`competitor_items`、关联 `orders`/分析/报告及磁盘文件。

### 7.6 GMV 说明与图表

| 概念 | 含义 |
|------|------|
| **GMV** | 成交总额；自营 = 订单「金额」按日汇总；竞品 = 价格×销量（估算）按快照日汇总 |
| **工作台折线** | 查 `orders`；近 7 天无数据时 **回退** 该店全部已上传订单日期（最多 7 个点） |
| **竞品双折线** | `dualTrends`；近 7 天无数据时回退档案内最近有数据的日期 |
| **分析页图表** | 来自 AI `/analyze` 的 `chartData`（读 CSV，非仅 orders） |

订单 CSV 的「下单时间」宜在**最近一周**，否则近 7 天窗口可能为空（已做回退）。示例 `orders_sample.csv` 已更新为 2026-05-12～05-18。

### 7.7 工作台 `latestFileId`

- `DashboardService.getOverview`：`latestFileId` **仅** 最近 `OWN_ORDERS` 文件，避免链到竞品文件进分析页 400。

### 7.8 店铺 API

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/shops` | `?type=OWN\|COMPETITOR` |
| POST | `/api/shops` | 仅 `OWN` |
| POST | `/api/shops/competitor` | multipart + 竞品 CSV |
| PUT/DELETE | `/api/shops/{id}` | 删除级联见 §7.5 |

### 7.9 竞品 / 工作台 API

| 方法 | 路径 | 积分 | 说明 |
|------|------|------|------|
| GET | `/api/compare/readiness` | — | 自营是否已分析 |
| POST | `/api/compare/upload` | 0 | 整理并入库竞品 |
| POST | `/api/compare/run` | 12 | 规则 + AI insight |
| POST | `/api/compare/report` | 12 | + dualTrends + reportMarkdown |
| POST | `/api/compare/agent-query` | 25 | 竞品问答 |
| GET | `/api/workbench/overview` | — | 含 gmv7d、statsScope |
| GET | `/api/workbench/trends` | — | 按 shopId、metric |

### 7.10 DeepSeek 与对比报告

- 竞品报告/解读 **已接入** DeepSeek；`/health` 含 `deepseekConfigured`
- Key 已配置但报告仍显示「规则引擎 / 暂不可用」→ **未重启 ai-service** 或 Key 无效（401）
- Key 已配置时 API 失败会 **抛错**，不再静默降级（避免误导）
- 未配置 Key 时仍使用 `compare_report.fallback_*` 本地规则报告

### 7.11 后端硬拦截（勿删）

| 类 | 行为 |
|----|------|
| `AnalysisService` / `ReportService` | `COMPETITOR_SNAPSHOT` → 400 |
| `FileService.upload` | 拒绝竞品走自营上传 |
| `ShopProfileService.create` | JSON 建竞品 → 400 |

---

## 8. C 端 API 速查（合并）

### 认证

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 注册 + 免费套餐 + 注册赠积分 |
| POST | `/api/auth/login` | JWT 7 天，含 `role` |
| POST | `/api/auth/logout` | 清缓存 |
| POST | `/api/auth/forgot-password` | 邮件验证码 |
| POST | `/api/auth/reset-password` | 重置密码 |

### 文件 / 分析 / 报告

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/file/upload` | **shopId** + file，`OWN_ORDERS` |
| POST | `/api/file/{fileId}/sync-orders` | 同步 orders |
| GET | `/api/analysis/result?fileId=` | 缓存/触发分析，**扣积分** |
| POST | `/api/analysis/run/{fileId}` | 强制分析 |
| POST | `/api/report/generate` | Markdown 日报 |
| GET | `/api/report/by-file?fileId=` | 无报告 **200 + null** |
| GET | `/api/report/list` | 历史报告 |
| GET | `/api/report/export/pdf?reportId=` | Pro PDF |

`ReportController` 路由顺序：`by-file` → `list` → `export/pdf` → `task/{taskId}` → `{reportId}`

### Agent / SQL（Pro + 积分）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/agent/query` | 多 Agent |
| POST | `/api/agent/sql` | 须 `fileId` |

### 账单

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/billing/products` | 商品 |
| GET | `/api/billing/wallet` | 余额、免费次数 |
| POST | `/api/billing/orders` | 下单 |
| POST | `/api/billing/orders/{orderNo}/mock-pay` | 开发模拟 |
| POST | `/api/billing/redeem` | 卡密兑换 |
| POST | `/api/billing/wechat/notify` | 微信回调（无 JWT） |

### Python AI（:8000）

| 方法 | 路径 |
|------|------|
| GET | `/health` |
| POST | `/analyze`, `/report/generate` |
| POST | `/agent/query`, `/agent/sql`, `/orders/import` |
| POST | `/competitor/import` |
| POST | `/compare/insight`, `/compare/report`, `/compare/agent-query` |

---

## 9. 监管后台 API（`/api/admin/**`，须 `role=ADMIN`）

登录：`http://localhost:5173/admin/login`（`.env` 中 `ADMIN_BOOTSTRAP_*`）

概览、用户管理、卡密批次、Token 监控、支付订单、商品、全站流水、审计日志 — 详见 `agents6.md`。

---

## 10. 前端路由

| 路径 | 页面 |
|------|------|
| `/login` | 登录/注册 |
| `/dashboard` | 运营工作台 |
| `/dashboard/upload` | 自营上传 |
| `/dashboard/compare` | 竞品分析 |
| `/dashboard/shops` | 我的店铺 |
| `/dashboard/reports` | 报告 |
| `/dashboard/billing` | 积分中心 |
| `/analysis/:fileId` | 分析详情 |
| `/admin/*` | 监管台 |

Vite 代理 `/api` → `http://localhost:8080`。

---

## 11. 关键代码约定（全阶段必守）

### Java 调 AI

- **必须** `AiServiceClient.postJson` + DTO（`ObjectMapper.writeValueAsString`）
- **禁止** `RestClient` 直接 `.body(String/Map)` → FastAPI **422 空 body**
- 路径：`filePath.replace('\\', '/')`
- 每次 `postJson` 前 `AiUsageHolder.clear()`

### 积分扣费

- `@CreditCheck` 替代旧 `@QuotaCheck`
- 禁止在带注解方法内 `this.runAnalysis()` → 用 `ObjectProvider.getObject().runAnalysis()`
- `@RequirePro` 先于 `@CreditCheck`（Agent/SQL/PDF）
- 402 → 前端引导 `/dashboard/billing`

### 分析缓存

- Redis `analysis:result:{fileId}`，1h

### 前端

- `request.js`：`{ code, message, data }`；`silent: true` 用于无报告
- `Analysis.vue`：`renderMarkdown` 按行解析，**勿**用错误 `replace` 回调
- Token：`localStorage.token`、`role`

### CSV

- 自营列别名：`analyzer.py` → `COLUMN_ALIASES`
- 竞品：上传即 **normalize**，见 `competitor_importer.py`

---

## 12. Redis Key 汇总

| 用途 | Key | TTL |
|------|-----|-----|
| 分析结果 | `analysis:result:{fileId}` | 1h |
| 每日免费次数 | `quota:{userId}:{date}` | 至次日零点 |
| 用户信息 | `userInfo::user:info:{userId}` | 30min |
| 限流 | `rate:{ip}:{METHOD}:{URI}` | 注解窗口 |
| 密码重置 | `reset:{email}` | 10min |
| 异步任务 | `task:{taskId}` | 1h |

---

## 13. 积分定价（默认）

| 功能 | 积分/次 | 备注 |
|------|---------|------|
| 数据分析 | 10 | |
| 运营日报 | 15 | |
| Agent 问答（分析页） | 25 | 需 Pro |
| SQL Agent | 20 | 需 Pro |
| PDF | 5 | 需 Pro |
| 竞品对比报告 | 12 | `compare_insight` |
| 竞品 Agent 问答 | 25 | `agent_query` |
| 竞品 CSV 上传 | 0 | |

注册赠送：`BILLING_REGISTER_GIFT_CREDITS`（默认 20）。每日免费次数：免费 1 / Pro 3。

---

## 14. 已踩坑总表（勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 分析 502，422 body missing | Java→AI 空 body | `AiServiceClient` |
| 报告/对比 404 或 502 | 旧 ai-service | 重启；查 `/health` 端点列表 |
| `by-file` 404 | 旧后端 | 已 200/null；前端 silent |
| renderMarkdown 报错 | replace 回调 | 按行重写 |
| 路径找不到文件 | Windows `\` | 统一 `/` |
| SQL 无数据 | 未 sync / 日期不对 | sync-orders；传 fileId |
| 免费用户第 2 次分析未拦 | `this.runAnalysis` | `ObjectProvider` |
| 支付成功积分不刷新 | 未 refreshPlan | 支付页调 `refreshPlan` |
| 竞品进分析页 400 | 竞品文件走 analysis | 分流 + latestFileId 仅 OWN |
| 竞品对比「DeepSeek 不可用」 | ai-service 未重启 / 旧 Key | 重启 ai-service；查 `deepseekConfigured` |
| 工作台/对比 GMV 图空 | 订单日期不在近 7 天 | 回退全量日期；重传近期订单 CSV |
| 删店铺失败「仍有上传文件」 | 旧逻辑禁止删 | 已级联删除 |
| 未分析就做竞品对比 | 无前置校验 | `/compare/readiness` + 400 |
| admin 401 | 密码哈希与 .env 不一致 | `ADMIN_BOOTSTRAP_SYNC_PASSWORD` 或 `reset_admin_password.py` |
| 改 .env 不生效 | 未保存/未重启 | Ctrl+S + 重启对应服务 |

---

## 15. 测试

```powershell
cd ai-service
pytest tests/ -q

cd backend
mvn test
```

重点：`CompareMatchUtilTest`、`CompareInsightValidatorTest`、`ShopProfileServiceTest`、`FileUploadWebMvcTest`、`CompareApiWebMvcTest`、`CompareServiceReadinessTest`、监管相关 Test。

---

## 16. 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT、微信密钥、`ADMIN_BOOTSTRAP_PASSWORD`、SMTP 授权码提交 Git
- SQL Agent 仅 **SELECT**
- 生产：关闭 `BILLING_MOCK_PAY_ENABLED`、`DEMO_UPGRADE_ENABLED`；`ADMIN_BOOTSTRAP_ENABLED=false`
- `WECHAT_NOTIFY_URL` 须公网 HTTPS

---

## 17. 分阶段文档索引

| 文件 | 内容 |
|------|------|
| `AGENTS.md` | MVP |
| `agents2.md` | 多 Agent、SQL、Redis |
| `agents3.md` | 套餐、Dashboard、租户 |
| `agents4.md` | 限流、邮件、Swagger、异步 |
| `agents5.md` | 积分、微信支付 |
| `agents6.md` | 监管后台、UI |
| `agents7.md` | 店铺、竞品、工作台（阶段细节） |
| **`Agent_all.md`** | **本总览** |
| `.env.example` | 环境变量模板 |
| `第一阶段_MVP开发手册.md` 等 | 原始开发手册 |

---

## 18. 第七阶段检验清单（当前）

### 已完成

- [x] 店铺档案 + 注册默认自营店
- [x] 自营/竞品 API 与页面分流
- [x] 竞品 CSV 自动整理 + 模板下载
- [x] 竞品分析前置：须先完成自营 AI 分析
- [x] 对比报告双折线 + DeepSeek（Key 有效且 ai-service 已重启）
- [x] 工作台 `latestFileId` 仅 `OWN_ORDERS`
- [x] 店铺删除级联
- [x] GMV 趋势近 7 天无数据时回退
- [x] 删除遗留 `ComparePage.vue`
- [x] BillingPage：竞品 12 / Agent 25 积分说明
- [x] 监管后台 + 积分 + MVP～四阶段能力

### 可选后续

- [ ] 竞品对比报告历史持久化表
- [ ] 前端分析页接入 async-run 进度
- [ ] 生产微信支付全量联调

---

*最后更新：整合 agents1～7 + 第七阶段 B 维护（竞品前置分析、CSV 整理、DeepSeek 重启说明、GMV 回退、店铺级联删除）。*
