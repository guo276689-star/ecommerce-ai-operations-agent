# AI 电商运营分析 Agent — 第三阶段上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`。本文档在 **AGENTS.md（MVP）** 与 **agents2.md（第二阶段）** 基础上融合第三阶段商业化能力，勿重复搭建架构或排查已解决问题。

## 项目定位

| 阶段 | 能力 |
|------|------|
| **第一阶段 MVP** | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **第二阶段** | LangGraph 多 Agent、用户画像、Insight 预警、SQL 自然语言查询、Redis 缓存、订单标准化入库 |
| **第三阶段（当前）** | 免费/Pro 套餐与每日额度、Dashboard 首页、历史报告列表、PDF 导出、Pro 自动日报定时任务、行级多租户隔离 |

## 目录结构

```
E-Commerce AI Operations Agent/
├── backend/                 # Spring Boot 3，端口 8080
│   ├── annotation/          # @QuotaCheck、@RequirePro
│   ├── aspect/              # QuotaAspect、ProPlanAspect
│   ├── config/              # MybatisPlusConfig、UserTenantHandler、Redis、Mail
│   ├── scheduler/           # DailyReportScheduler（每日 8:00）
│   └── service/             # PlanService、QuotaService、PdfExportService、DashboardService 等
├── frontend/                # Vue3 + Vite + Element Plus + ECharts，5173
│   ├── layouts/MainLayout.vue
│   ├── views/HomeDashboard.vue、UploadPage.vue、ReportsPage.vue、AccountSettings.vue
│   └── api/report.js        # PDF 二进制下载
├── ai-service/              # FastAPI + Pandas + LangGraph + DeepSeek，8000
│   ├── main.py              # /analyze、/report、/agent/*、/orders/import
│   ├── analyzer.py
│   ├── order_importer.py
│   ├── sql_agent.py
│   ├── db_connection.py
│   └── agents/              # LangGraph 多 Agent
├── sample-data/orders_sample.csv
├── scripts/
├── .env / .env.example
├── docker-compose.yml       # PostgreSQL + Redis
├── AGENTS.md                # MVP 维护说明（仍有效）
├── agents2.md               # 第二阶段说明
└── agents3.md               # 本文件（第三阶段）
```

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue3、Element Plus、ECharts、Axios、Vite |
| 后端 | Spring Boot 3.2、MyBatis Plus（租户插件）、JWT、BCrypt、PostgreSQL、Redis、Spring Mail、iText7、AOP |
| AI | FastAPI、Pandas、LangGraph、DeepSeek API、SQLAlchemy、psycopg2 |
| 缓存 | Redis（分析结果、用户套餐额度、@Cacheable 用户信息） |

## 环境与路径（均在 D 盘）

- 项目根目录：`D:/比赛/项目/项目二/E-Commerce AI Operations Agent`
- 数据根目录：`D:/ecommerce-agent-data`
- 上传文件：`D:/ecommerce-agent-data/uploads/{userId}/`
- 配置：复制 `.env.example` → `.env`，填写 `DEEPSEEK_API_KEY`

后端通过 `DotenvLoader` 加载上级目录 `.env`；AI 服务启动时也会尝试加载项目根 `.env`（含 `DB_*`）。

### 第三阶段可选环境变量（邮件）

```env
MAIL_ENABLED=false
MAIL_HOST=smtp.example.com
MAIL_PORT=587
MAIL_USERNAME=
MAIL_PASSWORD=
MAIL_FROM=noreply@ecommerce-agent.local
```

`app.mail.enabled=false` 时跳过发信，自动日报仍写入 `daily_reports` 表。

## 本地启动顺序

```powershell
# 1. PostgreSQL :5432、Redis :6379（可用 docker-compose up -d）

# 2. AI 服务（须先于分析 / 报告 / Agent）
cd ai-service
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
# 验证: http://localhost:8000/health
# 应含: "version":"2.1.0", endpoints 含 /agent/query、/agent/sql、/orders/import

# 3. 后端
cd backend
mvn spring-boot:run

# 4. 前端
cd frontend
npm install
npm run dev
# http://localhost:5173
```

端口占用时释放：

```powershell
Get-NetTCPConnection -LocalPort 8080,5173,8000 -ErrorAction SilentlyContinue |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
```

## 数据库（PostgreSQL `ecommerce_agent`）

| 表 | 说明 |
|----|------|
| `users` | 用户账号（BCrypt 密码） |
| `uploaded_files` | 上传记录；**租户列 `user_id`** |
| `analysis_results` | 分析结果 JSON（按 `file_id`，无 `user_id`，靠文件归属校验） |
| `reports` | 运营日报 Markdown；**租户列 `user_id`** |
| `orders` | SQL Agent 用；`file_id`、`owner_user_id`（**不走** `user_id` 租户插件） |
| `user_plan` | 套餐：`plan_type`(free/pro)、`daily_limit`、`used_today`、`reset_date` |
| `daily_reports` | Pro 自动日报：`user_id`、`report_date`、`content` |

- 表结构：`backend/src/main/resources/schema.sql`（启动时 `DatabaseInitializer` 执行）
- 注册时 `PlanService.initFreePlan(userId)` 创建免费套餐（每日 1 次分析）
- 老用户首次访问 `/api/user/me` 时 `getOrCreate` 自动补建 `user_plan`

### orders 表与上传同步（第二阶段，仍有效）

多 Agent 读 **磁盘 CSV**；SQL Agent 读 **PostgreSQL orders**。

1. `POST /api/file/upload` → 保存 → `OrderSyncService` → AI `POST /orders/import`
2. 分析页 `POST /api/file/{fileId}/sync-orders`（兼容历史上传）
3. SQL 必须传 `fileId`，按数据真实日期范围理解「上周」等

## 套餐与额度（第三阶段）

| 套餐 | 每日分析次数 | 能力 |
|------|--------------|------|
| **free** | 1 次 | 基础分析、图表、手动生成 Markdown 报告 |
| **pro** | 无限 | 多 Agent、SQL、PDF 导出、每日 8:00 自动日报 |

实现要点：

- `QuotaService`：Redis 键 `quota:{userId}:{yyyy-MM-dd}`，increment + 至次日零点 TTL
- `@QuotaCheck` + `QuotaAspect`：拦截 `AnalysisService.runAnalysis()`
- **内部调用须走代理**：`getResult()` 无缓存且无 DB 结果时，使用 `ObjectProvider<AnalysisService>.getObject().runAnalysis(fileId)`，**禁止** `this.runAnalysis()`（会绕过 AOP）
- **禁止** 在 `@RequiredArgsConstructor` 中注入 `@Lazy AnalysisService self`（易触发 Spring 循环依赖启动失败）
- `@RequirePro` + `ProPlanAspect`：拦截 Controller 上标注的方法
- 演示升级：`POST /api/user/upgrade`（无支付，仅改 `user_plan`）

## 多租户行级隔离

- `UserTenantHandler` + `TenantLineInnerInterceptor`
- 自动注入 `user_id` 的表：`uploaded_files`、`reports`、`daily_reports`、`user_plan`
- **排除**：`users`、`analysis_results`、`orders`（`orders` 用 `owner_user_id`，由业务/SQL Agent 过滤）
- 定时任务遍历 Pro 用户时：`UserPlanMapper.selectAllProPlans()` 带 `@InterceptorIgnore(tenantLine = "true")`，循环内 `UserContext.setUserId` 再生成日报
- 注册写 `user_plan`：`insertPlanIgnoreTenant` 忽略租户（注册时无 JWT Context）

## API 一览

### 认证（无需 Token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 注册（自动创建 free 套餐） |
| POST | `/api/auth/login` | 登录，JWT 7 天 |

### 需 Header：`Authorization: Bearer <token>`

#### MVP + 第二阶段（保留）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/user/me` | 用户信息 + **套餐/剩余次数**（@Cacheable 30min） |
| POST | `/api/auth/logout` | 登出并清除用户缓存 |
| GET | `/api/user/plan` | 套餐详情 |
| POST | `/api/user/upgrade` | 演示升级 Pro |
| GET | `/api/dashboard/overview` | 首页：指标、摘要、预警、latestFileId |
| POST | `/api/file/upload` | 上传 + 自动订单入库 |
| POST | `/api/file/{fileId}/sync-orders` | 手动同步 orders |
| GET | `/api/analysis/result?fileId=` | 分析结果（Redis 1h；无结果时触发分析并 **扣额度**） |
| POST | `/api/analysis/run/{fileId}` | 强制重新分析（**扣额度**） |
| POST | `/api/report/generate` | 生成 Markdown 报告 |
| GET | `/api/report/by-file?fileId=` | 无报告时 **200 + data:null** |
| GET | `/api/report/list` | 当前用户全部手动报告 |
| GET | `/api/report/{reportId}` | 按 ID 查询 |
| GET | `/api/report/export/pdf?reportId=` | **Pro**：PDF 文件流 |
| GET | `/api/daily-reports` | Pro 自动日报列表 |
| POST | `/api/agent/query` | **Pro**：多 Agent |
| POST | `/api/agent/sql` | **Pro**：自然语言 SQL |

### ReportController 路由顺序（重要）

以下路径 **必须** 写在 `GET /{reportId}` **之前**：

`GET /by-file` → `GET /list` → `GET /export/pdf` → `GET /{reportId}`

### Python AI 服务（`AI_SERVICE_URL`，默认 8000）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/health` | 版本与端点列表 |
| POST | `/analyze` | `{ fileId, filePath }` |
| POST | `/report/generate` | `{ fileId, filePath, dateFrom?, dateTo? }` |
| POST | `/agent/query` | `{ fileId, filePath, question }` |
| POST | `/agent/sql` | `{ question, fileId?, ownerUserId? }` |
| POST | `/orders/import` | `{ fileId, filePath, ownerUserId }` |

前端 Vite 将 `/api` 代理到 `http://localhost:8080`（`frontend/vite.config.js`）。

## 多 Agent 架构（LangGraph）

```
START → master → sales → user → insight → report → END
```

前端 `Analysis.vue`：图表、报告、多 Agent、SQL；Pro 功能带锁图标与升级引导。

## 前端路由（第三阶段）

| 路径 | 页面 |
|------|------|
| `/login` | 登录/注册 |
| `/dashboard` | 数据概览（HomeDashboard） |
| `/dashboard/upload` | 上传入口 |
| `/dashboard/reports` | 手动报告 + 自动日报 |
| `/dashboard/account` | 用户画像入口（Pro） |
| `/dashboard/settings` | 账户与升级 |
| `/analysis/:fileId` | 分析详情（无侧栏布局） |

- 布局：`layouts/MainLayout.vue`（顶栏套餐/剩余次数/升级）
- PDF：`frontend/src/api/report.js` 使用 `responseType: 'blob'`，勿走统一 JSON 拦截解析

## 关键代码约定（修改时遵守）

### Java 调用 AI 服务

- **必须**使用 `AiServiceClient`（`RestTemplate` + `ObjectMapper.writeValueAsString`）。
- **禁止** `RestClient` 直接 `.body(String)` / `.body(Map)` → FastAPI **422**。
- 路径：`filePath.replace('\\', '/')`。

### Redis

| 用途 | Key / TTL |
|------|-----------|
| 分析结果 | `analysis:result:{fileId}`，1h |
| 每日额度 | `quota:{userId}:{date}`，至次日零点 |
| 用户信息 | `userInfo::user:info:{userId}`，30min |

### PDF 导出

- `PdfExportService` + iText7，中文字体 `STSongStd-Light`（`font-asian` 依赖）
- 仅 Pro；Controller 返回 `application/pdf` + `Content-Disposition`

### 自动日报

- `DailyReportScheduler`：`@Scheduled(cron = "0 0 8 * * ?")`
- `DailyReportJobService`：查 Pro 用户 → 最近上传文件 → AI `/report/generate`（昨日日期）→ `daily_reports` → 可选邮件

### 前端 Axios（`request.js`）

- 响应 `{ code, message, data }`；`silent: true` 用于无报告等场景
- 403 套餐/额度：分析页与上传页应引导 `POST /api/user/upgrade`

### 报告 Markdown 渲染

- `Analysis.vue` 按行解析；**勿**用带捕获组的 `replace` + `substring` 回调。

### CSV 列名别名

见 `ai-service/analyzer.py` 的 `COLUMN_ALIASES`；参考 `sample-data/orders_sample.csv`。

## 已踩坑与处理（勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 分析 502，422 `body` missing | Java→AI 请求体为空 | `AiServiceClient` |
| 报告 404（英文 detail） | 旧版 AI | 重启 ai-service，查 `/health` 2.1.0 |
| `by-file` 404 | 旧后端 | 已 200/null；前端 silent |
| `renderMarkdown` 报错 | replace 回调错误 | 按行重写 |
| 8080 / 8000 占用 | 旧进程 | 先杀端口再启动 |
| 上传后找不到文件 | Windows 反斜杠 | 路径统一 `/` |
| SQL 无数据 / file_id 不存在 | 未 sync / 未迁移 | sync-orders；重启后端跑 schema |
| **免费用户第 2 次分析未拦截** | `this.runAnalysis()` 绕过 AOP | 用 `ObjectProvider.getObject().runAnalysis()` |
| **后端启动循环依赖** | 构造器注入 `@Lazy self` | 改用 `ObjectProvider<AnalysisService>` |
| **历史报告列表为空** | 前端未调列表 API | `GET /api/report/list` + `ReportsPage.loadManual()` |
| **PDF 下载乱码/失败** | 走 JSON 拦截器 | 独立 axios + `blob` |
| **租户查不到他人数据仍担心** | 需确认插件生效 | 查 `uploaded_files` 等是否带 `user_id` 条件 |

## 阶段检验清单

### 第一阶段 MVP（已完成）

- [x] 注册/登录、上传、图表、AI 摘要、Markdown 日报

### 第二阶段（已完成）

- [x] 多 Agent、用户画像、Insight、SQL Agent、Redis 分析缓存、orders 入库

### 第三阶段（已完成）

- [x] 免费版每日 1 次分析额度 + 友好升级提示
- [x] Pro 演示升级 + 无限分析
- [x] Dashboard 概览（销量/GMV/新用户/摘要/预警）
- [x] `GET /api/report/list` 历史手动报告
- [x] Pro：PDF 导出、多 Agent、SQL
- [x] Pro：每日 8:00 自动日报（`daily_reports` + 可选邮件）
- [x] 行级多租户（`user_id` 插件 + 文件目录隔离）

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent 第三阶段（D 盘）。
请先读 @agents3.md（或 @agents2.md / @AGENTS.md）和 @.env.example，
确认 backend:8080、frontend:5173、ai-service:8000（health 2.1.0）。
我的需求是：________
不要重做登录/上传/分析/套餐/报告/多Agent/SQL/租户 主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT、邮件密码提交 Git。
- SQL Agent 仅 **SELECT**（`sql_agent.validate_sql`）。
- 用户密码仅存 BCrypt 哈希。
- `POST /api/user/upgrade` 为演示接口，生产需接支付与鉴权。

## 相关文档

| 文档 | 说明 |
|------|------|
| `AGENTS.md` | MVP 维护说明 |
| `agents2.md` | 第二阶段（多 Agent、SQL、Redis） |
| `agents3.md` | 本文件（第三阶段商业化） |
| `第三阶段_商业化准备手册.md` | 阶段需求与 Prompt 模板 |
| `第二阶段_功能完善手册.md` | 第二阶段需求 |
| `第一阶段_MVP开发手册.md` | MVP 步骤 |
| `AI电商运营分析Agent_创业版项目建设方案.md` | 整体方案 |

---

*最后更新：第三阶段商业化（套餐额度、Dashboard、PDF、自动日报、多租户）完成后的维护说明。*
