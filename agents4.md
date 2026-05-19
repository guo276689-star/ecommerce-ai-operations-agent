# AI 电商运营分析 Agent — 第四阶段上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`。本文档在 **AGENTS.md（MVP）**、**agents2.md（第二阶段）**、**agents3.md（第三阶段）** 基础上融合第四阶段企业级加固能力，勿重复搭建架构或排查已解决问题。

## 项目定位

| 阶段 | 能力 |
|------|------|
| **第一阶段 MVP** | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **第二阶段** | LangGraph 多 Agent、用户画像、Insight 预警、SQL 自然语言查询、Redis 缓存、订单标准化入库 |
| **第三阶段** | 免费/Pro 套餐与每日额度、Dashboard、历史报告、PDF 导出、Pro 自动日报、行级多租户 |
| **第四阶段（当前）** | 事务一致性、密码强度、接口限流、忘记密码、Swagger 文档、Actuator 监控、异步 AI 任务 |

## 目录结构（第四阶段新增）

```
E-Commerce AI Operations Agent/
├── backend/
│   ├── annotation/          # @QuotaCheck、@RequirePro、@RateLimit
│   ├── aspect/              # QuotaAspect、ProPlanAspect、RateLimitAspect
│   ├── config/
│   │   ├── AsyncConfig.java       # @EnableAsync，aiTaskExecutor 4/10
│   │   ├── OpenApiConfig.java     # springdoc OpenAPI 信息
│   │   └── DotenvLoader.java      # 加载 .env，同步 app.mail.enabled
│   ├── service/
│   │   ├── AsyncAnalysisService.java
│   │   ├── AsyncReportService.java
│   │   └── TaskTrackerService.java
│   └── dto/
│       ├── ForgotPasswordRequest.java
│       └── ResetPasswordRequest.java
├── frontend/
│   └── views/Login.vue            # 注册密码校验、忘记密码两步弹窗
├── agents4.md                     # 本文件
├── agents3.md / agents2.md / AGENTS.md
└── .env / .env.example            # 含 MAIL_* 配置
```

## 技术栈（第四阶段补充）

| 层级 | 新增 |
|------|------|
| 后端 | springdoc-openapi、spring-boot-starter-actuator、Spring Mail（忘记密码/日报通知）、`@Transactional`、AOP 限流 |
| 运维 | `/docs` Swagger UI、`/actuator/health|info|metrics` |
| 异步 | `@Async("aiTaskExecutor")` + Redis 任务状态 `task:{taskId}` |

## 环境与配置

### `.env` 必读

- 配置写在项目根目录 **`.env`**，由 `DotenvLoader.load()` 在 `main()` 中加载（**先于** Spring 启动）。
- **修改 `.env` 后必须 Ctrl+S 保存并重启 backend**，不会热更新。
- `DotenvLoader` 加载 `MAIL_ENABLED` 时会同步 `System.setProperty("app.mail.enabled", ...)`。

### 邮件（QQ 邮箱示例）

```env
MAIL_ENABLED=true
MAIL_HOST=smtp.qq.com
MAIL_PORT=587
MAIL_USERNAME=你的QQ号@qq.com
MAIL_PASSWORD=SMTP授权码
MAIL_FROM=你的QQ号@qq.com
```

| 变量 | 说明 |
|------|------|
| `MAIL_ENABLED` | `true` 才发信；`false` 时跳过 SMTP，`MailNotificationService` 仅打日志 |
| `MAIL_PASSWORD` | **SMTP 授权码**，不是 QQ 登录密码 |
| `MAIL_FROM` | 须与 `MAIL_USERNAME` 一致（QQ 要求） |

忘记密码要求：**注册时填写且与重置时相同的邮箱**；查用户用 `LOWER(email)` 不区分大小写。

### Actuator 与邮件健康检查

`application.yml`：

```yaml
management.health.mail.enabled: ${app.mail.enabled:false}
```

`MAIL_ENABLED=false` 时不探测 SMTP，避免 `/actuator/health` 误报 **DOWN**。启用邮件且 SMTP 配置正确后，health 中会出现 `mail: UP`。

## 本地启动顺序

与第三阶段相同；第四阶段无新增服务端口。

```powershell
# 验证点（第四阶段）
# http://localhost:8080/docs          — Swagger UI
# http://localhost:8080/actuator/health — 应 UP（mail 随 MAIL_ENABLED）
# http://localhost:5173/login         — 忘记密码弹窗
```

## 第四阶段功能说明

### 1. 事务 `@Transactional`

以下方法已加事务，修改时注意传播与回滚：

| 类 | 方法 |
|----|------|
| `UserService` | `register`、`resetPassword` |
| `AnalysisService` | `runAnalysis` |
| `ReportService` | `generate` |
| `PlanService` | `initFreePlan`、`syncUsedToday`、`upgradeToPro` |
| `DailyReportJobService` | `generateForUser` |

### 2. 密码复杂度

- **后端**：`RegisterRequest`、`ResetPasswordRequest` — `@Size(min=8)` + `@Pattern`（大小写字母 + 数字）。
- **前端**：`Login.vue` 中 `validatePassword` 同步校验。
- 登录**不**强制复杂度（仅注册与重置密码）。

### 3. 接口限流 `@RateLimit`

- 实现：`RateLimitAspect` + Redis 固定窗口（`INCR` + 首次请求设 TTL）。
- Key：`rate:{ip}:{METHOD}:{URI}`（按接口独立计数）。
- 超限返回 **429**，文案含等待秒数。

| 接口 | 限制 |
|------|------|
| `POST /api/auth/login` | 10 次/分钟 |
| `POST /api/auth/register` | 5 次/分钟 |
| `POST /api/auth/forgot-password` | 3 次/分钟 |
| `POST /api/auth/reset-password` | 3 次/分钟 |
| `POST /api/analysis/run/{fileId}` | 3 次/分钟 |
| `POST /api/analysis/async-run/{fileId}` | 3 次/分钟 |
| `POST /api/report/generate` | 3 次/分钟 |
| `POST /api/report/async-generate` | 3 次/分钟 |

自定义 Key：注解 `key = "..."`（非空时覆盖默认）。

### 4. 忘记密码

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/forgot-password` | body: `{ email }`，6 位验证码写入 Redis `reset:{email}`，TTL **10 分钟** |
| POST | `/api/auth/reset-password` | body: `{ email, code, newPassword }`，成功后删除 Redis 键 |

- 邮箱不存在时 **仍返回 200**（不暴露是否存在）。
- 验证码：`String.format("%06d", ...)`，比较前经 `normalizeCode()` **补全 6 位**（解决前导零 / JSON 数字丢失）。
- 邮箱经 `normalizeEmail()`：`trim` + `toLowerCase`。
- 前端：`Login.vue` 两步弹窗（0=邮箱发码，1=验证码+新密码）；`WebConfig` 已排除 JWT。

**注意**：每次「发送验证码」会**覆盖** Redis 中的码；重置成功**一次性消费**；过期需重新发送。

### 5. Swagger（springdoc-openapi）

| URL | 说明 |
|-----|------|
| http://localhost:8080/docs | Swagger UI |
| http://localhost:8080/api-docs | OpenAPI JSON |

`OpenApiConfig` 配置标题与描述；`springdoc.show-actuator: true` 可在文档中看到 Actuator 端点。

### 6. Actuator 监控

暴露：`health`、`info`、`metrics`（见 `application.yml` `management.endpoints.web.exposure.include`）。

JWT **不**拦截 `/actuator/**`、`/docs`、`/api-docs`（非 `/api/**` 路径）。

### 7. 异步 AI 调用

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/analysis/async-run/{fileId}` | 返回 `{ taskId }`，后台 `AsyncAnalysisService` |
| GET | `/api/analysis/task/{taskId}` | 轮询任务状态 |
| POST | `/api/report/async-generate` | body 同 `ReportGenerateRequest`，返回 `{ taskId }` |
| GET | `/api/report/task/{taskId}` | 轮询任务状态 |

任务状态（Redis `task:{taskId}`，TTL **1h**）：

`PENDING` → `RUNNING` → `COMPLETED` | `FAILED`

- 线程池：`AsyncConfig` — core=4，max=10，queue=20，前缀 `ai-async-`。
- 异步分析仍走 `AnalysisService.runAnalysis()`（含额度 `@QuotaCheck`）。
- **前端尚未接入**异步轮询 UI，仅后端 API 可用。

## API 一览（第四阶段增量）

### 认证（无需 Token，JWT 已排除）

在 agents3 基础上增加：

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/forgot-password` | 发送重置验证码（需 `MAIL_ENABLED=true`） |
| POST | `/api/auth/reset-password` | 验证码 + 新密码重置 |

### 需 Token（第四阶段增量）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/analysis/async-run/{fileId}` | 异步分析 |
| GET | `/api/analysis/task/{taskId}` | 分析任务状态 |
| POST | `/api/report/async-generate` | 异步生成报告 |
| GET | `/api/report/task/{taskId}` | 报告任务状态 |

第三阶段其余 API（套餐、Dashboard、PDF、多 Agent、SQL、租户等）**保持不变**，见 `agents3.md`。

## Redis Key 汇总（第四阶段）

| 用途 | Key | TTL |
|------|-----|-----|
| 分析结果 | `analysis:result:{fileId}` | 1h |
| 每日额度 | `quota:{userId}:{date}` | 至次日零点 |
| 用户信息缓存 | `userInfo::user:info:{userId}` | 30min |
| 接口限流 | `rate:{ip}:{METHOD}:{URI}` | 注解 `windowSeconds` |
| 密码重置码 | `reset:{email}` | 10min |
| 异步任务 | `task:{taskId}` | 1h |

## 关键代码约定（第四阶段）

### `.env` 与邮件

- 改 `.env` → **保存文件** → **重启 backend**。
- 日志若出现 `邮件未启用，跳过密码重置邮件发送` → `MAIL_ENABLED` 未生效或未保存。
- 启动日志应有：`已加载 .env: ...\E-Commerce AI Operations Agent\.env`。

### 忘记密码 / 验证码

- 注册邮箱与重置邮箱一致（大小写不敏感）。
- 使用**最新一封**邮件中的 6 位码；以 `0` 开头的码必须输满 6 位。
- 后端已 `normalizeCode`；前端 `Login.vue` 限制仅数字输入。

### 限流

- 勿将不同接口共用同一 `key`（已按 URI 区分）。
- 算法为**固定窗口**，非滑动窗口。

### 异步任务

- `TaskTrackerService` 使用 `RedisTemplate<String, String>` + JSON 序列化状态。
- 报告任务路由：`GET /api/report/task/{taskId}` 写在 `ReportController`，勿与 `GET /{reportId}` 冲突（已在 `/{reportId}` 之前）。

### 仍须遵守（agents3 / AGENTS）

- Java 调 AI **必须** `AiServiceClient`；路径 `replace('\\', '/')`。
- 分析额度：`ObjectProvider<AnalysisService>.getObject().runAnalysis()`，禁止 `this.runAnalysis()`。
- `ReportController` 路由顺序：`by-file` → `list` → `export/pdf` → `task/{taskId}` → `{reportId}`。
- `Analysis.vue` Markdown 按行解析，勿用错误 `replace` 回调。

## 已踩坑与处理（第四阶段，勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 配置了邮件仍收不到 | `.env` 未保存到磁盘或 backend 未重启 | Ctrl+S + 重启；看日志是否「邮件未启用」 |
| `/actuator/health` 503 DOWN | `MailHealthIndicator` 探测失败 | `MAIL_ENABLED=false` 或配好 SMTP；`management.health.mail.enabled` 已绑定 |
| 忘记密码总提示验证码无效 | 前导零丢失、用了旧邮件的码、已用过一次 | `normalizeCode`；重新发码；用最新 6 位 |
| 接口「误」限流 | 旧版 Key 按 IP+阈值共用 | 已改为按 `METHOD:URI` 区分 |
| Swagger 500 | 旧 backend 无 springdoc | 重启 backend，访问 `/docs` |
| 异步端点无 UI | 仅后端实现 | 可后续在 `Analysis.vue` 接轮询 |

## 阶段检验清单

### 第四阶段（已完成）

- [x] 核心写操作 `@Transactional`
- [x] 注册/重置密码：8 位 + 大小写 + 数字（前后端）
- [x] Redis 限流：登录/注册/分析/报告/忘记密码
- [x] 忘记密码：发码 + 重置 + `Login.vue` 弹窗
- [x] Swagger UI `/docs`
- [x] Actuator `health` / `info` / `metrics`
- [x] 异步分析/报告 + `task/{taskId}` 轮询
- [x] 邮件配置与 health 联动、验证码规范化

### 可选后续

- [ ] 前端分析页接入 `async-run` + 任务进度条
- [ ] 生产环境支付接入（替代演示 `upgrade`）

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent 第四阶段（D 盘）。
请先读 @agents4.md（或 @agents3.md / @AGENTS.md）和 @.env.example，
确认 backend:8080、frontend:5173、ai-service:8000；
改 .env 后已保存并重启 backend。
我的需求是：________
不要重做登录/套餐/分析/报告/多Agent/租户/限流/忘记密码 主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT、**SMTP 授权码** 提交 Git。
- `MAIL_PASSWORD` 为 QQ **授权码**，定期轮换。
- 限流按 IP，生产建议在网关再加一层。
- `POST /api/user/upgrade` 仍为演示接口。

## 相关文档

| 文档 | 说明 |
|------|------|
| `AGENTS.md` | MVP 维护说明 |
| `agents2.md` | 第二阶段 |
| `agents3.md` | 第三阶段商业化 |
| `agents4.md` | 本文件（企业级加固） |
| `第三阶段_商业化准备手册.md` | 第三阶段需求 |
| `.env.example` | 环境变量模板（含 `MAIL_*`） |

---

*最后更新：第四阶段（事务、密码强度、限流、忘记密码、Swagger、Actuator、异步 AI）完成后的维护说明。*
