# AI 电商运营分析 Agent — 项目上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`，在此 MVP 基础上继续开发，勿重复搭建架构或排查已解决问题。

## 项目定位

第一阶段 MVP：用户上传 CSV/Excel → AI 分析 → 图表展示 → 生成 Markdown 运营日报。

## 目录结构

```
E-Commerce AI Operations Agent/
├── backend/          # Spring Boot 3，端口 8080，包名 com.ecommerce.agent
├── frontend/         # Vue3 + Vite + Element Plus + ECharts，端口 5173
├── ai-service/       # Python FastAPI + Pandas + DeepSeek，端口 8000
├── sample-data/      # 示例 orders_sample.csv
├── scripts/          # setup-d-drive.ps1 等
├── .env              # 本地配置（勿提交 Git）
├── .env.example
├── docker-compose.yml
└── AGENTS.md         # 本文件
```

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue3、Element Plus、ECharts、Axios、Vite |
| 后端 | Spring Boot 3.2、MyBatis Plus、JWT、BCrypt、PostgreSQL |
| AI | FastAPI、Pandas、DeepSeek API |
| 缓存/其他 | Redis（已配置，MVP 用户数据在 PostgreSQL） |

## 环境与路径（均在 D 盘）

- 项目根目录：`D:/比赛/项目/项目二/E-Commerce AI Operations Agent`
- 数据根目录：`D:/ecommerce-agent-data`
- 上传文件：`D:/ecommerce-agent-data/uploads/{userId}/`
- 配置：复制 `.env.example` → `.env`，填写 `DEEPSEEK_API_KEY`

后端启动前通过 `DotenvLoader` 加载上级目录 `.env`（在 `EcommerceAgentApplication.main` 中调用）。

## 本地启动顺序

```powershell
# 1. 确保 PostgreSQL :5432、Redis :6379 已运行

# 2. AI 服务（必须先于分析/报告）
cd ai-service
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
# 验证: http://localhost:8000/health
# 应含: "version":"1.1.0", "endpoints":["/analyze","/report/generate"]

# 3. 后端
cd backend
mvn spring-boot:run

# 4. 前端
cd frontend
npm install
npm run dev
# 访问 http://localhost:5173
```

端口占用时先释放：

```powershell
Get-NetTCPConnection -LocalPort 8080,5173,8000 -ErrorAction SilentlyContinue |
  ForEach-Object { Stop-Process -Id $_.OwningProcess -Force -ErrorAction SilentlyContinue }
```

## 数据库（PostgreSQL `ecommerce_agent`）

| 表 | 说明 |
|----|------|
| `users` | id, username, password(BCrypt), email, created_at |
| `uploaded_files` | 上传记录，含 file_path |
| `analysis_results` | 分析结果 JSON |
| `reports` | 运营日报 Markdown |

**无管理员/角色字段**，所有用户平等，按 `user_id` 隔离文件与报告。

表结构见 `backend/src/main/resources/schema.sql`，启动时 `DatabaseInitializer` 自动执行。

## API 一览

### 认证（无需 Token）

- `POST /api/auth/register`
- `POST /api/auth/login` → 返回 JWT（7 天）

### 需 Header：`Authorization: Bearer <token>`

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/user/me` | 当前 userId |
| POST | `/api/file/upload` | multipart `file`，csv/xlsx，最大 20MB |
| GET | `/api/analysis/result?fileId=` | 无缓存则触发分析 |
| POST | `/api/analysis/run/{fileId}` | 强制重新分析 |
| POST | `/api/report/generate` | body: `{ fileId, dateFrom?, dateTo? }` |
| GET | `/api/report/by-file?fileId=` | 无报告时 **200 + data:null**（勿再返回 404） |
| GET | `/api/report/{reportId}` | 按报告 ID 查询 |

前端 Vite 将 `/api` 代理到 `http://localhost:8080`（见 `frontend/vite.config.js`）。

### Python AI 服务（`AI_SERVICE_URL`，默认 8000）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/health` | 健康检查 + 版本/端点列表 |
| POST | `/analyze` | body: `{ fileId, filePath }` |
| POST | `/report/generate` | body: `{ fileId, filePath, dateFrom?, dateTo? }` |

## 关键代码约定（修改时遵守）

### Java 调用 AI 服务

- **必须**使用 `com.ecommerce.agent.client.AiServiceClient`（内部 `RestTemplate` + `ObjectMapper.writeValueAsString`）。
- **禁止**用 `RestClient` 直接 `.body(String)` 或 `.body(Map)` 调 AI，曾导致 FastAPI 收到空 body → **422**。
- 请求体 DTO：`AiAnalyzeRequest`、`AiReportRequest`。
- 文件路径传给 AI 前：`filePath.replace('\\', '/')`。

### ReportController 路由顺序

- `GET /by-file` **必须**写在 `GET /{reportId}` **之前**，避免 `by-file` 被当成 reportId。

### 前端 Axios（`frontend/src/api/request.js`）

- 统一响应格式 `{ code, message, data }`，`code !== 200` 时弹错。
- 可选 `config.silent: true`（如 `loadExistingReport`），避免「尚无报告」时弹红字。
- Token 存 `localStorage.token`。

### 报告 Markdown 渲染

- `frontend/src/views/Analysis.vue` 中 `renderMarkdown()` 已按行解析（标题/列表/表格）。
- **勿**恢复使用带捕获组的 `replace(..., (match, offset, full) => full.substring(...))`，会触发 `substring is not a function`。

### CSV 列名（AI 自动识别别名）

销量、金额、转化率、下单时间、商品名等，见 `ai-service/analyzer.py` 中 `COLUMN_ALIASES`。  
不必与数据库表一致；参考 `sample-data/orders_sample.csv`。

## 已踩坑与处理（勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 分析 502，422 `body` missing | Java→AI 请求体为空 | 使用 `AiServiceClient` |
| 报告 404 `Not Found`（detail 英文） | 8000 上是旧版 AI，无 `/report/generate` | 重启 `ai-service`，查 `/health` |
| `by-file` 404「尚未生成报告」 | 旧后端或无历史报告 | 已改为 200/null；前端 silent |
| 图表有、报告区空白 + JS 报错 | `renderMarkdown` replace 回调参数错误 | 已重写 `renderMarkdown` |
| 8080 启动失败 | 端口占用 | 先杀旧 Java 进程 |
| 上传成功但分析找不到文件 | 路径反斜杠 | 已统一为正斜杠 |

## 阶段检验清单（MVP 已完成）

- [x] 注册/登录
- [x] 上传 CSV/Excel（D 盘 uploads）
- [x] 销量折线图、GMV 柱状图
- [x] AI 摘要与建议
- [x] 生成 Markdown 运营日报

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent MVP（D 盘）。
请先读 @AGENTS.md 和 @.env.example，确认 backend:8080、frontend:5173、ai-service:8000。
我的需求是：________
不要重做登录/上传/分析/报告主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT 提交到 Git。
- 用户密码仅存 BCrypt 哈希于 `users.password`。

## 相关文档

- `第一阶段_MVP开发手册.md` — 原始开发步骤
- `AI电商运营分析Agent_创业版项目建设方案.md` — 整体方案

---

*最后更新：MVP 第一阶段完成后的维护说明。*
