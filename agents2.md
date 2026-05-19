# AI 电商运营分析 Agent — 第二阶段上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`。本文档在 **AGENTS.md（MVP）** 基础上融合第二阶段能力说明，勿重复搭建架构或排查已解决问题。

## 项目定位

| 阶段 | 能力 |
|------|------|
| **第一阶段 MVP** | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **第二阶段（当前）** | LangGraph 多 Agent 协同、用户画像、Insight 异常预警、SQL 自然语言查询、Redis 缓存、上传数据标准化入库 |

## 目录结构

```
E-Commerce AI Operations Agent/
├── backend/                 # Spring Boot 3，端口 8080
├── frontend/                # Vue3 + Vite + Element Plus + ECharts，5173
├── ai-service/              # FastAPI + Pandas + LangGraph + DeepSeek，8000
│   ├── main.py              # /analyze、/report、/agent/*、/orders/import
│   ├── analyzer.py          # MVP 单文件分析
│   ├── order_importer.py    # CSV/Excel → orders 表
│   ├── sql_agent.py         # 自然语言 SQL（按 fileId 过滤）
│   ├── db_connection.py     # PostgreSQL 连接池
│   └── agents/              # LangGraph 多 Agent
│       ├── state.py         # AgentState
│       ├── graph.py         # StateGraph 编排
│       ├── nodes.py         # master / sales / user / insight / report
│       ├── metrics.py       # 销售 & 用户指标提取
│       ├── prompts_agent.py # 各 Agent System Prompt
│       └── deepseek.py      # 统一 DeepSeek 调用
├── sample-data/orders_sample.csv
├── scripts/
├── .env / .env.example
├── docker-compose.yml       # PostgreSQL + Redis
├── AGENTS.md                # MVP 维护说明（仍有效）
└── agents2.md               # 本文件（第二阶段）
```

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue3、Element Plus、ECharts、Axios、Vite |
| 后端 | Spring Boot 3.2、MyBatis Plus、JWT、BCrypt、PostgreSQL、Redis Cache |
| AI | FastAPI、Pandas、LangGraph、DeepSeek API、SQLAlchemy、psycopg2 |
| 缓存 | Redis（分析结果 RedisTemplate；用户信息 `@Cacheable`） |

## 环境与路径（均在 D 盘）

- 项目根目录：`D:/比赛/项目/项目二/E-Commerce AI Operations Agent`
- 数据根目录：`D:/ecommerce-agent-data`
- 上传文件：`D:/ecommerce-agent-data/uploads/{userId}/`
- 配置：复制 `.env.example` → `.env`，填写 `DEEPSEEK_API_KEY`

后端通过 `DotenvLoader` 加载上级目录 `.env`；AI 服务启动时也会尝试加载项目根 `.env`（含 `DB_*` 供 SQL Agent / 订单入库）。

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
| `uploaded_files` | 上传记录与 `file_path` |
| `analysis_results` | 分析结果 JSON（按 `file_id`） |
| `reports` | 运营日报 Markdown |
| `orders` | **SQL Agent 查询表**；上传后标准化写入，含 `file_id`、`owner_user_id` |

**无管理员/角色字段**，按 `user_id` / `file_id` 隔离。

- 表结构：`backend/src/main/resources/schema.sql`（启动时 `DatabaseInitializer` 执行）
- 示例种子：`seed-orders.sql`（演示用；实际上传数据以 **sync 入库** 为准）

### orders 表与上传同步（重要）

多 Agent 读 **磁盘 CSV**；SQL Agent 读 **PostgreSQL orders**。

流程：

1. 用户 `POST /api/file/upload` → 保存文件 → `OrderSyncService` 调用 AI `POST /orders/import`
2. 分析页进入时 `POST /api/file/{fileId}/sync-orders`（兼容历史上传）
3. `order_importer.py` 按 `analyzer.COLUMN_ALIASES` 映射列名，删除同 `file_id` 旧数据后插入
4. SQL 查询必须带 `fileId`，并按 **该文件数据的真实日期范围** 理解「上周/最近一周」（不用 `CURRENT_DATE` 硬套）

## API 一览

### 认证（无需 Token）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/register` | 注册 |
| POST | `/api/auth/login` | 登录，JWT 7 天 |

### 需 Header：`Authorization: Bearer <token>`

#### MVP（保留）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/user/me` | 当前用户信息（**@Cacheable** 30 分钟） |
| POST | `/api/auth/logout` | 登出并清除 `user:info:{userId}` 缓存 |
| POST | `/api/file/upload` | multipart `file`，csv/xlsx，最大 20MB；**自动订单入库** |
| POST | `/api/file/{fileId}/sync-orders` | 手动将已上传文件同步到 `orders` |
| GET | `/api/analysis/result?fileId=` | 分析结果（**Redis 缓存 1h**，key `analysis:result:{fileId}`） |
| POST | `/api/analysis/run/{fileId}` | 强制重新分析（会 evict 缓存） |
| POST | `/api/report/generate` | body: `{ fileId, dateFrom?, dateTo? }` |
| GET | `/api/report/by-file?fileId=` | 无报告时 **200 + data:null** |
| GET | `/api/report/{reportId}` | 按报告 ID 查询 |

#### 第二阶段新增

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/agent/query` | body: `{ fileId, question }` → 多 Agent 协同 |
| POST | `/api/agent/sql` | body: `{ question, fileId }` → 自然语言 SQL（**必须传 fileId**） |

前端 Vite 将 `/api` 代理到 `http://localhost:8080`（`frontend/vite.config.js`）。

### Python AI 服务（`AI_SERVICE_URL`，默认 8000）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/health` | 版本与端点列表 |
| POST | `/analyze` | `{ fileId, filePath }` |
| POST | `/report/generate` | `{ fileId, filePath, dateFrom?, dateTo? }` |
| POST | `/agent/query` | `{ fileId, filePath, question }` |
| POST | `/agent/sql` | `{ question, fileId?, ownerUserId? }` |
| POST | `/orders/import` | `{ fileId, filePath, ownerUserId }` |

## 多 Agent 架构（LangGraph）

```
START → master（DeepSeek 路由 intents）
     → sales（销售指标 + AI）
     → user（用户画像 + AI）
     → insight（规则 + AI 异常）
     → report（汇总 Markdown）
     → END
```

| Agent | 职责 | 结果键 |
|-------|------|--------|
| Master | 解析问题，决定 `intents[]` | `intents` |
| Sales | 销量/GMV/转化率/趋势 | `agent_results.sales` |
| User Behavior | 新客/回购/流失/健康度 | `agent_results.user_behavior` |
| Insight | 商品骤降、流失率、转化率预警 | `agent_results.insights` |
| Report | 综合 Markdown 报告 | `finalReport` |

前端 `Analysis.vue`：多 Agent 问答区、用户画像卡片、Insight 预警、SQL 查询区（传 `fileId`）。

## 关键代码约定（修改时遵守）

### Java 调用 AI 服务

- **必须**使用 `com.ecommerce.agent.client.AiServiceClient`（`RestTemplate` + `ObjectMapper.writeValueAsString`）。
- **禁止** `RestClient` 直接 `.body(String)` / `.body(Map)` → FastAPI **422 空 body**。
- DTO：`AiAnalyzeRequest`、`AiReportRequest`、`AiAgentQueryRequest`、`AiOrdersImportRequest`。
- 路径：`filePath.replace('\\', '/')`。

### Redis 缓存

| 用途 | 实现 | Key / TTL |
|------|------|-----------|
| 分析结果 | `AnalysisCacheService`（RedisTemplate） | `analysis:result:{fileId}`，1 小时 |
| 用户信息 | `UserProfileService`（@Cacheable） | `userInfo::user:info:{userId}`，30 分钟 |
| 登出清除 | `AuthController.logout` → `evictUserCache` | — |

### ReportController 路由顺序

`GET /by-file` **必须**在 `GET /{reportId}` **之前**。

### 前端 Axios（`frontend/src/api/request.js`）

- 响应 `{ code, message, data }`，`code !== 200` 弹错。
- `config.silent: true` 用于尚无报告等场景。
- Token：`localStorage.token`。

### 报告 Markdown 渲染

- `Analysis.vue` 的 `renderMarkdown()` 按行解析。
- **勿**使用带捕获组的 `replace(..., (match, offset, full) => full.substring(...))`。

### CSV 列名别名

见 `ai-service/analyzer.py` 的 `COLUMN_ALIASES`；`order_importer.py` 另支持订单号、用户ID 别名。参考 `sample-data/orders_sample.csv`。

### Python 代码风格

- `main.py` 顶部 `import httpx`，**勿**在 `call_deepseek_for_report()` 内重复导入。
- 数据库连接统一用 `db_connection.get_engine()`，避免 `sql_agent` ↔ `order_importer` 循环引用。

## 已踩坑与处理（勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 分析 502，422 `body` missing | Java→AI 请求体为空 | 使用 `AiServiceClient` |
| 报告 404（英文 detail） | 旧版 AI 无 `/report/generate` | 重启 ai-service，查 `/health` |
| `by-file` 404 | 旧后端 | 已改 200/null；前端 silent |
| `renderMarkdown` 报错 | replace 回调参数错误 | 已按行重写 |
| 8080 / 8000 端口占用 | 旧进程未退出 | 先杀进程再启动 |
| 上传后分析找不到文件 | Windows 反斜杠路径 | 统一为正斜杠 |
| **SQL Agent 无数据** | 查的是种子表 + `CURRENT_DATE` 上周，与 CSV 日期不符 | 上传后 **sync-orders**；SQL 传 **fileId**；按数据范围理解「上周」 |
| **SQL 报 file_id 列不存在** | 库表未迁移 | 重启后端执行 schema `ALTER`；或手动 `ADD COLUMN file_id` |
| `/health` 仍为 1.1.0 | 8000 上是旧进程 | 杀 8000 进程后重启 ai-service |

## 阶段检验清单

### 第一阶段 MVP（已完成）

- [x] 注册/登录
- [x] 上传 CSV/Excel
- [x] 销量折线图、GMV 柱状图
- [x] AI 摘要与建议
- [x] 生成 Markdown 运营日报

### 第二阶段（已完成）

- [x] 自然语言多 Agent（如「最近销量为什么下降？」）
- [x] 用户画像：新用户 / 回购 / 流失分布
- [x] Insight 异常与 Top 问题
- [x] SQL Agent 按当前文件查询（如「销量最高的 5 个商品」）
- [x] 分析结果 Redis 缓存（二次请求 &lt; 100ms 级）
- [x] 上传文件标准化写入 `orders`

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent 第二阶段（D 盘）。
请先读 @agents2.md（或 @AGENTS.md）和 @.env.example，
确认 backend:8080、frontend:5173、ai-service:8000（health 2.1.0）。
我的需求是：________
不要重做登录/上传/分析/报告/多Agent/SQL/Redis 主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT 提交 Git。
- SQL Agent 仅允许 **SELECT**；禁止 INSERT/UPDATE/DELETE 等（`sql_agent.validate_sql`）。
- 用户密码仅存 BCrypt 哈希。

## 相关文档

| 文档 | 说明 |
|------|------|
| `AGENTS.md` | MVP 阶段维护说明（本文件为其扩展） |
| `第二阶段_功能完善手册.md` | 阶段需求与 Prompt 模板 |
| `第一阶段_MVP开发手册.md` | MVP 开发步骤 |
| `AI电商运营分析Agent_创业版项目建设方案.md` | 整体方案 |
| `第三阶段_商业化准备手册.md` | 下一阶段（未实施） |

---

*最后更新：第二阶段功能完善（多 Agent、SQL 入库、Redis 缓存）完成后的维护说明。*
