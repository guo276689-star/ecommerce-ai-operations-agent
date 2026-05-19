# AI 电商运营分析 Agent — 第六阶段上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`。本文档在 **agents5.md**（积分 + 微信支付）基础上融合 **第六阶段运营监管后台**，勿重复搭建架构或排查已解决问题。

## 项目定位

| 阶段 | 能力 |
|------|------|
| **第一阶段 MVP** | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **第二阶段** | LangGraph 多 Agent、用户画像、Insight、SQL Agent、Redis 缓存、订单入库 |
| **第三阶段** | 免费/Pro 套餐、Dashboard、历史报告、PDF、Pro 自动日报、行级多租户 |
| **第四阶段** | 事务、密码强度、限流、忘记密码、Swagger、Actuator、异步 AI 任务 |
| **第五阶段** | 积分钱包、按次扣费、微信扫码充值/Pro 订阅、AI Token 用量日志、账单 Web 页 |
| **第六阶段（当前）** | 监管后台 + C 端卡密兑换；统一 UI 主题（`theme.css`）；Dashboard 指标与图表修复 |

## 目录结构（第六阶段新增）

```
E-Commerce AI Operations Agent/
├── backend/
│   ├── admin/                              # 监管 API（均需 ADMIN）
│   │   ├── AdminDashboardController.java
│   │   ├── AdminUserController.java
│   │   ├── AdminRedemptionController.java
│   │   ├── AdminUsageController.java
│   │   ├── AdminOrderController.java
│   │   ├── AdminProductController.java
│   │   ├── AdminLedgerController.java
│   │   └── AdminAuditController.java
│   ├── config/
│   │   ├── AdminBootstrapRunner.java       # 初始管理员 + 密码同步
│   │   └── DotenvLoader.java               # ADMIN_* → app.admin.*
│   ├── interceptor/
│   │   └── AdminInterceptor.java           # /api/admin/** 校验 role
│   ├── service/
│   │   ├── AdminUserService.java
│   │   ├── AdminStatsService.java
│   │   ├── AdminLedgerService.java
│   │   ├── AdminProductService.java
│   │   ├── AdminAuditService.java
│   │   └── RedemptionCodeService.java
│   ├── util/
│   │   └── RedemptionCodeUtil.java
│   ├── user/
│   │   ├── UserRole.java
│   │   └── UserStatus.java
│   └── dto/admin/                          # 调账、卡密批次、商品等 DTO
├── frontend/
│   ├── index.html                          # Google Fonts: Fira Sans + Fira Code
│   ├── src/main.js                           # import ./styles/theme.css
│   ├── src/styles/theme.css                  # Design Tokens + Element Plus 主色覆盖
│   ├── src/layouts/
│   │   ├── MainLayout.vue                    # C 端侧栏 #0F172A、顶栏积分等宽字体
│   │   └── AdminLayout.vue                   # 监管侧栏（菜单 emoji 前缀）
│   ├── src/api/admin.js
│   ├── src/views/
│   │   ├── Login.vue                         # 蓝系登录页
│   │   └── HomeDashboard.vue                 # stat-card KPI；转化率/新客数展示
│   └── src/views/admin/
│       ├── AdminLogin.vue
│       ├── DashboardOverview.vue             # stat-card + 趋势图（注册/收入元/Token）
│       ├── UserManage.vue
│       ├── CreditLedger.vue
│       ├── ProductManage.vue
│       ├── RedemptionCodes.vue
│       ├── TokenMonitor.vue
│       ├── PaymentOrders.vue
│       └── AuditLogs.vue
├── scripts/
│   ├── reset_admin_password.py             # 紧急重置 admin 密码哈希
│   └── reset-admin-pw.sql                    # 由脚本生成，勿提交含真实哈希
├── agents6.md                              # 本文件
└── .env / .env.example                     # 含 ADMIN_BOOTSTRAP_*
```

## 技术栈（第六阶段补充）

| 层级 | 新增 |
|------|------|
| 后端 | JWT `role` Claim、`JwtInterceptor` 校验 `DISABLED`、`AdminInterceptor`、JdbcTemplate 聚合统计 |
| 后端 | `DashboardService` 解析 `conversionRate`（来自分析 `metrics_json`） |
| 前端 | `/admin/*` 路由、`localStorage.role`、监管侧栏布局 |
| 前端 | `theme.css` CSS 变量；Fira Sans / Fira Code；侧栏 `#0F172A`、页面背景 `#F8FAFC` |
| 数据 | `users.role/status`、`admin_audit_logs`、`credit_redemption_codes` |
| 积分 | `credit_ledger.biz_type` 新增 `ADJUST`、`REDEEM` |

## 环境与配置

### `.env` 必读（第六阶段新增）

与前期相同：**根目录 `.env`**，`DotenvLoader.load()` 在 `main()` 最先执行；**保存后重启 backend**。

```env
# ----- 监管后台 -----
ADMIN_BOOTSTRAP_ENABLED=true
ADMIN_BOOTSTRAP_USERNAME=admin
ADMIN_BOOTSTRAP_PASSWORD=你的强密码
# 管理员已存在时，启动是否用上方密码覆盖库中 BCrypt（本地开发默认 true）
ADMIN_BOOTSTRAP_SYNC_PASSWORD=true
```

| 变量 | 说明 |
|------|------|
| `ADMIN_BOOTSTRAP_ENABLED` | `false` 时不自动创建/同步管理员 |
| `ADMIN_BOOTSTRAP_USERNAME` | 初始管理员用户名，默认 `admin` |
| `ADMIN_BOOTSTRAP_PASSWORD` | 创建或同步时写入库的明文密码（BCrypt 入库） |
| `ADMIN_BOOTSTRAP_SYNC_PASSWORD` | `true` 且已有 ADMIN 时，每次启动按 `.env` 更新密码哈希 |

`DotenvLoader` 会将 `ADMIN_*` 同步为 Spring 属性 `app.admin.*`（避免只写进 `System.setProperty` 但 `@ConfigurationProperties` 读不到的问题）。

`application.yml` 绑定：`app.admin.bootstrap-enabled` 等。

### 数据库与 D 盘（Navicat 说明）

| 路径 | 内容 |
|------|------|
| `D:/ecommerce-agent-data/postgres` | Docker PostgreSQL **真实数据**（`docker-compose.yml` 挂载） |
| `C:/Users/.../Navicat/PostgreSQL/Servers/...` | 仅为 **Navicat 连接配置**，不是库文件 |

Navicat 应连接：`localhost:5432` / 库 `ecommerce_agent` / 用户 `postgres`（与 `.env` 的 `DB_*` 一致），即与后端读写**同一套库**。

**旧库升级**：若 backend 启动报 `column "role" does not exist`，说明第六阶段 `ALTER` 未执行，可：

```powershell
docker exec ecommerce-postgres psql -U postgres -d ecommerce_agent -c "ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(16) NOT NULL DEFAULT 'USER'; ALTER TABLE users ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'; ALTER TABLE users ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP;"
```

（`admin_audit_logs`、`credit_redemption_codes` 由 `schema.sql` 在启动时 `CREATE IF NOT EXISTS`）

## 本地启动与验收

```powershell
# 1. PostgreSQL :5432、Redis :6379（推荐 docker compose up -d）
# 2. ai-service :8000
# 3. backend :8080（读 .env 后 AdminBootstrapRunner 执行）
# 4. frontend :5173

# 监管台登录（勿与普通用户混淆）
# http://localhost:5173/admin/login
# 账号：ADMIN_BOOTSTRAP_USERNAME / ADMIN_BOOTSTRAP_PASSWORD

# C 端卡密兑换
# http://localhost:5173/dashboard/billing → 卡密兑换
```

## UI 主题（第六阶段后期）

| 文件 | 说明 |
|------|------|
| `frontend/src/styles/theme.css` | 全局颜色/圆角/阴影；`--el-color-primary` 等覆盖 Element Plus |
| `MainLayout.vue` / `AdminLayout.vue` | 侧栏统一深色 `#0F172A`，菜单圆角与活跃态蓝色半透明 |
| `HomeDashboard.vue` | 4 列 `stat-card`（销量/GMV/新客数/转化率）；转化率需有分析数据 |
| `admin/DashboardOverview.vue` | 8 列 KPI + ECharts；`metric` 切换注册量/收入(元)/Token，标题与 Y 轴随指标变化 |
| `Login.vue` / `AdminLogin.vue` | 蓝系渐变背景 |

**未统一换肤的页面**（仍用 Element 默认卡片样式）：账单、用户管理子页、上传分析等，属预期内。

**字体**：`index.html` 引用 Google Fonts；离线环境会回退 PingFang / 微软雅黑。

## 第六阶段 API 一览

### 认证（与普通用户共用）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/login` | 返回 `token, userId, username, role`；`role=ADMIN` 可进监管台 |
| POST | `/api/auth/register` | 仅创建 `role=USER`，**不能**注册管理员 |

管理员接口前缀 **`/api/admin/**`**：先过 `JwtInterceptor`（Token + 未禁用），再过 `AdminInterceptor`（`role=ADMIN`）。

### 数据概览

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/dashboard/overview?range=7d\|30d` | 用户/收入/Token/积分等卡片 |
| GET | `/api/admin/dashboard/trends?metric=registrations\|revenue\|tokens&days=7` | 趋势折线；`revenue` 为 **分(fen)** 累计，前端图表 **÷100** 显示为元 |

### 用户管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/users?page&size&keyword&plan&status` | `plan=pro\|free` 为 SQL JOIN `user_plan` 过滤 |
| GET | `/api/admin/users/{id}` | 详情含 plan、wallet |
| PUT | `/api/admin/users/{id}/status` | body: `{ status: ACTIVE\|DISABLED }` |
| POST | `/api/admin/users/{id}/credits` | body: `{ delta, remark }` → `biz_type=ADJUST` |
| POST | `/api/admin/users/{id}/pro` | body: `{ days, giftCredits? }` |
| POST | `/api/admin/users/{id}/reset-password` | body: `{ newPassword }` |

### 积分卡密（监管端）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/admin/redemption-codes/batch` | body: `{ credits, count, validDays?, remark? }`，单次最多 500 |
| GET | `/api/admin/redemption-codes?page&size` | 卡密列表 |
| POST | `/api/admin/redemption-codes/{id}/revoke` | 作废未使用卡密 |

### C 端卡密兑换（需用户 JWT）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/billing/redeem` | body: `{ code }` → `biz_type=REDEEM` |

### Token 监控

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/usage/summary?from&to` | 汇总 + `byAction` |
| GET | `/api/admin/usage/logs?page&size&userId&action` | 明细分页 |

### 支付订单 / 商品 / 流水 / 审计

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/orders?page&size&status` | 全站 `payment_orders` |
| GET | `/api/admin/products` | 全部商品（含下架） |
| POST | `/api/admin/products` | 新增商品 |
| PUT | `/api/admin/products/{productId}` | 更新（**不可改** productId） |
| POST | `/api/admin/products/{productId}/enabled?enabled=true\|false` | 上下架 |
| GET | `/api/admin/ledger?page&size&userId&bizType&from&to&keyword` | 全站 `credit_ledger` |
| GET | `/api/admin/audit-logs?page&size` | 管理员操作审计 |

第五阶段及以前 API 见 **agents5.md** / **agents4.md**。

### C 端 Dashboard 指标（`/api/dashboard/overview`）

| 字段 | 来源 | 前端展示 |
|------|------|----------|
| `totalSales` / `gmv` | 最近分析 `metrics_json` | HomeDashboard stat-card |
| `newUsers` | 订单维度新客（非平台注册数） | 文案：**新客数（订单）** |
| `conversionRate` | `metrics_json` 的 `conversionRate` 或 `conversion_rate` | 格式化为百分比；无分析时为 `--` |
| `lastSummary` / `alerts` | 分析结果 | 摘要与预警卡片 |

## 数据库（第六阶段）

| 表/列 | 说明 |
|-------|------|
| `users.role` | `USER` \| `ADMIN` |
| `users.status` | `ACTIVE` \| `DISABLED`（禁用后 JWT 校验失败） |
| `users.last_login_at` | 登录时更新 |
| `admin_audit_logs` | 调账、卡密批次、商品变更等审计 |
| `credit_redemption_codes` | 卡密；`status`: UNUSED \| USED \| REVOKED |

卡密格式：16 位 `A-Z2-9`（无 0/O/1/I），展示可带横杠；入库为归一化后字符串。

## 关键代码约定（第六阶段）

### 权限链

```
请求 /api/admin/**
  → JwtInterceptor：Bearer Token，users.status != DISABLED
  → UserContext：userId + role（来自 JWT）
  → AdminInterceptor：role 必须为 ADMIN
  → Controller
```

`JwtUtil.generateToken(userId, username, role)`；旧 Token 无 `role` 时视为 `USER`。

### 管理员初始化（`AdminBootstrapRunner`）

1. `ADMIN_BOOTSTRAP_ENABLED=false` → 跳过  
2. 已有 `role=ADMIN` 且 `bootstrap-sync-password=true` → 按 `.env` 更新该用户密码哈希  
3. 无 ADMIN：若用户名已存在 → 提升为 ADMIN **并写入 .env 密码**  
4. 否则 insert 新管理员 + `initFreePlan` + `initWallet`  

**禁止**通过注册接口创建 ADMIN。

### 积分与审计

- 调账：`CreditService.adjustCredits` → `biz_type=ADJUST`  
- 卡密兑换：`RedemptionCodeService.redeem` → `markUsed` 行锁 + `biz_type=REDEEM`  
- 写操作：`AdminAuditService.log(...)` 记入 `admin_audit_logs`  

### 前端

| 路径 | 说明 |
|------|------|
| `/admin/login` | 仅 `role===ADMIN` 可进 `/admin/dashboard` |
| `/login` | 普通用户；若 `role=ADMIN` 也会跳转 `/admin/dashboard` |

- Token / `role` / `username` 存 `localStorage`  
- **退出登录**：`MainLayout` 与 `AdminLayout` 均清除 `token`、`username`、`role`  
- `request.js`：`401` 在 `/admin` 下跳转 `/admin/login`；`403` 提示无管理员权限  
- 监管 API 封装在 `frontend/src/api/admin.js`  
- KPI 数字样式：`.stat-value` / `.font-mono` 使用 `theme.css` 中的 Fira Code  

### 仍须遵守（agents5 / agents4 / AGENTS）

- `AiServiceClient` + 路径 `replace('\\', '/')`  
- 扣费 `@CreditCheck`、微信回调验签、支付幂等  
- `ReportController` 路由顺序  

## 已踩坑与处理（第六阶段，勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 后端启动失败 `column "role" does not exist` | 旧库未跑第六阶段 `ALTER` | 手动 `ALTER` 或确认 `DatabaseInitializer` 执行 `schema.sql` |
| admin 密码与 `.env` 不一致 401 | 创建时未读到 `ADMIN_BOOTSTRAP_PASSWORD`；或库中哈希为旧值 | 设 `ADMIN_BOOTSTRAP_SYNC_PASSWORD=true` 重启；或 `python scripts/reset_admin_password.py` + docker psql 执行生成的 sql |
| PowerShell 里 `psql -c` 更新密码仍 401 | `$` 被转义，BCrypt 哈希损坏 | 用 `scripts/reset_admin_password.py` 生成 sql 文件再 `docker exec -f` |
| 监管台 403 | 普通用户 Token 或 JWT 无 `role=ADMIN` | 用 admin 账号登录 `/admin/login` |
| Navicat 看不到新表 | 连的是本机另一套 PostgreSQL，非 Docker | 改连 `localhost:5432` `ecommerce_agent`，数据目录在 `D:/ecommerce-agent-data/postgres` |
| 用户列表套餐筛选不准 | 曾用内存过滤 | 已改为 SQL JOIN `user_plan`（`plan=pro` 须未过期） |
| C 端转化率一直 `--` | 未上传分析或 `metrics_json` 无转化率字段 | 先完成一次分析；后端已解析 `conversionRate` |
| 监管台收入曲线数值很大 | API 返回分为单位 | 前端 `DashboardOverview` 已 ÷100，标题为「收入（元）」 |

## 阶段检验清单

### 第六阶段（已完成）

- [x] `users.role/status` + JWT `role` + `AdminInterceptor`
- [x] `AdminBootstrapRunner` + `ADMIN_BOOTSTRAP_SYNC_PASSWORD`
- [x] 监管台：概览 / 用户 / 卡密 / Token / 订单 / 商品 / 流水 / 审计
- [x] C 端 `POST /api/billing/redeem`
- [x] 用户列表 `plan=pro|free` SQL 筛选
- [x] 单元测试：`RedemptionCodeUtilTest`、`JwtUtilRoleTest`、`RedemptionCodeServiceTest`、`AdminApiWebMvcTest`、`AdminLedgerServiceTest`
- [x] `theme.css` + 双布局侧栏主题；登录页蓝系渐变
- [x] HomeDashboard：`conversionRate` 解析与百分比展示；监管台趋势图指标切换与收入单位

### 可选后续

- [ ] 监管台：用户详情页独立路由、导出 CSV
- [ ] 其余子页面（账单、上传、用户管理等）统一 `stat-card` 风格
- [ ] 商品改价后清理 `plan_products` 相关缓存
- [ ] 生产：`ADMIN_BOOTSTRAP_ENABLED=false`，关闭 `bootstrap-sync-password`
- [ ] 多角色（客服只读、财务）
- [ ] 字体本地化（避免依赖 Google Fonts CDN）

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent 第六阶段（监管后台 + agents5 积分）。
请先读 @agents6.md 和 @.env.example，确认 backend:8080、frontend:5173、ai-service:8000。
改 .env 后已保存并重启 backend。
我的需求是：________
不要重做登录/积分扣费/微信验签/监管后台主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`ADMIN_BOOTSTRAP_PASSWORD`、JWT 提交 Git。  
- 生产：`ADMIN_BOOTSTRAP_ENABLED=false`、`ADMIN_BOOTSTRAP_SYNC_PASSWORD=false`。  
- 监管操作记入 `admin_audit_logs`；卡密批次导出请限制权限。  
- 限流仍按 IP；监管写接口建议内网或 VPN。

## 相关文档

| 文档 | 说明 |
|------|------|
| `agents5.md` | 积分 + 微信支付 |
| `agents4.md` | 限流 / 邮件 / 异步 |
| `agents3.md` | 套餐 / Dashboard |
| `AGENTS.md` | MVP |
| `agents6.md` | 本文件 |
| `.env.example` | 含 `ADMIN_BOOTSTRAP_*` |

---

*最后更新：第六阶段（监管后台 + UI 主题 + Dashboard 转化率/收入图表修复 + 密码同步与踩坑表）。*
