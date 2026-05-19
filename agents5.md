# AI 电商运营分析 Agent — 第五阶段上下文（供 Cursor / AI 助手）

> 新会话请先阅读本文件与 `.env.example`。本文档在 **AGENTS.md**、**agents2.md**、**agents3.md**、**agents4.md** 基础上融合第五阶段 **Web 商业化（积分制 + 微信 Native 扫码支付）**，勿重复搭建架构或排查已解决问题。

## 项目定位

| 阶段 | 能力 |
|------|------|
| **第一阶段 MVP** | 上传 CSV/Excel → AI 分析 → 图表 → Markdown 运营日报 |
| **第二阶段** | LangGraph 多 Agent、用户画像、Insight、SQL Agent、Redis 缓存、订单入库 |
| **第三阶段** | 免费/Pro 套餐、Dashboard、历史报告、PDF、Pro 自动日报、行级多租户 |
| **第四阶段** | 事务、密码强度、限流、忘记密码、Swagger、Actuator、异步 AI 任务 |
| **第五阶段** | 积分钱包、按次扣费、微信扫码充值/Pro 订阅、AI Token 用量日志、账单 Web 页 |

## 目录结构（第五阶段新增）

```
E-Commerce AI Operations Agent/
├── backend/
│   ├── billing/
│   │   ├── BillingController.java      # 商品/钱包/流水/下单/mock-pay
│   │   └── WechatPayController.java    # 微信回调 notify（验签+解密）
│   ├── credit/
│   │   ├── CreditAction.java
│   │   └── CreditCheck.java
│   ├── aspect/
│   │   └── CreditAspect.java           # 扣费 + 失败退款 + usage 落库
│   ├── client/
│   │   ├── AiServiceClient.java        # postJson 前 clear ThreadLocal，解析 usage
│   │   └── AiUsageHolder.java
│   ├── config/
│   │   ├── BillingProperties.java
│   │   └── WechatPayProperties.java
│   ├── entity/                         # UserWallet, CreditLedger, PaymentOrder, ...
│   ├── mapper/                         # PaymentOrderMapper.markPaidIfPending
│   ├── service/
│   │   ├── CreditService.java
│   │   ├── CreditBillingService.java
│   │   ├── PaymentOrderService.java
│   │   ├── PaymentFulfillmentService.java
│   │   ├── WechatPayService.java
│   │   ├── BillingService.java
│   │   ├── PlanProductService.java
│   │   └── AiUsageLogService.java
│   └── scheduler/
│       └── SubscriptionExpireScheduler.java
├── frontend/
│   ├── src/api/billing.js
│   ├── src/views/BillingPage.vue
│   ├── src/views/BillingPayPage.vue    # 二维码 + 轮询 + 支付后刷新积分
│   └── src/layouts/MainLayout.vue      # 顶栏积分、充值入口
├── ai-service/
│   ├── analyzer.py / main.py           # 响应含 usage
│   └── agents/                         # deepseek 返回 usage，nodes 累加 total_usage
├── agents5.md                          # 本文件
├── 第四阶段_web开发手册.md              # 第五阶段产品与开发手册（文件名历史遗留）
└── .env / .env.example                 # 含 WECHAT_*、BILLING_*
```

## 技术栈（第五阶段补充）

| 层级 | 新增 |
|------|------|
| 后端 | `com.github.wechatpay-apiv3:wechatpay-java`、积分 AOP、`SELECT FOR UPDATE` 钱包、`markPaidIfPending` 幂等 |
| 前端 | `qrcode` 生成付款码、账单/支付页、`request.js` 402 引导充值 |
| AI | FastAPI 响应统一带 `usage`（`prompt_tokens` / `completion_tokens`） |
| 数据 | `user_wallet`、`credit_ledger`、`payment_orders`、`subscriptions`、`ai_usage_logs`、`plan_products` |

## 计费模型（定稿）

### 两套获取方式

| 方式 | 用户感知 | 系统行为 |
|------|----------|----------|
| **积分充值** | 购买积分包 | `payment_orders` → 回调/mock → `credit_ledger` 入账 |
| **Pro 套餐** | 月/年卡 | 更新 `user_plan` + `expire_at` + 赠送积分 + 提高 `daily_free_quota` |

### 默认定价（`plan_products` 表 + `app.billing.credit-costs`）

| 项目 | 免费版 | Pro（未过期） |
|------|--------|----------------|
| 每日免费次数 | 1 | 3 |
| 注册赠送 | 20 积分（`BILLING_REGISTER_GIFT_CREDITS`） | — |
| Pro 开通赠送 | — | 月卡 500 / 年卡 6000（见商品表） |
| 基础分析 | 10 积分/次 | 同上 |
| 生成报告 | 15 积分/次 | 同上 |
| 多 Agent | 25 积分/次 | 需 **Pro 未过期**（`@RequirePro`） |
| SQL Agent | 20 积分/次 | 需 Pro |
| PDF 导出 | 5 积分/次 | 需 Pro |

默认商品：`pack_100`、`pack_500`、`pro_monthly`、`pro_yearly`（见 `schema.sql` 种子数据）。

### 扣费顺序（`CreditBillingService` + `CreditAspect`）

```
@CreditCheck 进入
  → 1) 今日免费次数剩余？（Redis quota:{userId}:{date} + user_plan.daily_free_quota）
  → 2) 是 → consumeQuota，不扣积分
  → 3) 否 → CreditService.consumeCredits
  → 4) 不足 → HTTP 402，前端引导 /dashboard/billing
  → 5) 执行业务；AI 失败 → refund（退回免费次数或积分）
  → 6) 成功 → AiUsageHolder 中的 usage 写入 ai_usage_logs
```

**Pro 不再「无限次分析」**；`QuotaService` 已去掉 Pro 跳过额度逻辑。

## 环境与配置

### `.env` 必读（第五阶段新增）

与第四阶段相同：**根目录 `.env`**，`DotenvLoader.load()` 在 `main()` 最先执行；**保存后重启 backend**。

```env
# ----- 微信支付（Native 扫码）-----
WECHAT_PAY_ENABLED=false
WECHAT_APP_ID=wx________________
WECHAT_MCH_ID=________________
WECHAT_API_V3_KEY=________________          # 32 位 APIv3 密钥
WECHAT_MERCHANT_SERIAL_NO=________________
WECHAT_PRIVATE_KEY_PATH=D:/ecommerce-agent-data/certs/apiclient_key.pem
WECHAT_NOTIFY_URL=https://your-domain.com/api/billing/wechat/notify

# ----- 计费 -----
BILLING_REGISTER_GIFT_CREDITS=20
BILLING_MOCK_PAY_ENABLED=true               # 开发：支付页「模拟支付成功」
DEMO_UPGRADE_ENABLED=true                   # false 时隐藏 POST /api/user/upgrade
```

| 变量 | 说明 |
|------|------|
| `WECHAT_PAY_ENABLED` | `false` 时 Native 返回 mock `codeUrl`；**notify 接口返回 403**（防伪造回调） |
| `WECHAT_PRIVATE_KEY_PATH` | 商户平台下载的 `apiclient_key.pem`（私钥，非 cert） |
| `BILLING_MOCK_PAY_ENABLED` | `true` 且微信未启用时，允许 `POST .../mock-pay` |
| `DEMO_UPGRADE_ENABLED` | 控制演示升级接口（`PlanController` `@ConditionalOnProperty`） |

`application.yml` 绑定：`app.billing.*`、`app.wechat.*`、`app.demo-upgrade-enabled`。

## 本地启动顺序

与前期相同；第五阶段无新端口。

```powershell
# 1. PostgreSQL :5432、Redis :6379
# 2. ai-service :8000
# 3. backend :8080
# 4. frontend :5173

# 验证点（第五阶段）
# http://localhost:5173/dashboard/billing     — 钱包、商品、流水
# http://localhost:5173/dashboard/billing/pay/{orderNo} — 扫码/模拟支付
# http://localhost:8080/api/billing/products — 需 JWT
```

## 第五阶段 API 一览

### 账单（需 JWT）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/billing/products` | 积分包 + Pro 商品 |
| GET | `/api/billing/wallet` | 余额、今日免费剩余、Pro 到期 |
| GET | `/api/billing/ledger?page=&size=` | 积分流水 |
| POST | `/api/billing/orders` | body: `{ productId }` → `{ orderNo, codeUrl, mockPayEnabled }` |
| GET | `/api/billing/orders/{orderNo}` | 轮询 PENDING/PAID |
| GET | `/api/billing/orders/history` | 支付历史 |
| POST | `/api/billing/orders/{orderNo}/mock-pay` | 开发模拟支付（需 mock 开关） |

### 微信回调（无 JWT，已排除拦截）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/billing/wechat/notify` | 验签 + AES-GCM 解密；仅 `WECHAT_PAY_ENABLED=true` |

`WebConfig` 已排除：`/api/billing/wechat/notify`。

### 演示升级（可选）

| 方法 | 路径 | 条件 |
|------|------|------|
| POST | `/api/user/upgrade` | `DEMO_UPGRADE_ENABLED=true` |

生产请设 `DEMO_UPGRADE_ENABLED=false`，改走支付开通 Pro。

### 第四阶段及以前 API

认证、分析、报告、多 Agent、Dashboard、异步任务、Swagger、Actuator 等见 **agents4.md** / **agents3.md**。

## 数据库（第五阶段）

| 表 | 说明 |
|----|------|
| `user_wallet` | 积分余额（与流水一致） |
| `credit_ledger` | 流水：RECHARGE / CONSUME / GIFT / REFUND |
| `payment_orders` | 商户订单；状态 PENDING / PAID |
| `subscriptions` | Pro 订阅记录 |
| `ai_usage_logs` | Token 与扣费核算 |
| `plan_products` | 可售商品配置 |
| `user_plan` | 新增 `expire_at`、`daily_free_quota` |

## Redis Key 汇总（含第五阶段）

| 用途 | Key | TTL |
|------|-----|-----|
| 分析结果 | `analysis:result:{fileId}` | 1h |
| 每日免费次数 | `quota:{userId}:{date}` | 至次日零点 |
| 用户信息缓存 | `userInfo::user:info:{userId}` | 30min（支付履约后 evict） |
| 限流 | `rate:{ip}:{METHOD}:{URI}` | 注解窗口 |
| 密码重置码 | `reset:{email}` | 10min |
| 异步任务 | `task:{taskId}` | 1h |

## 关键代码约定（第五阶段）

### 扣费与 AOP

- 使用 **`@CreditCheck(action, cost)`**，已替换原 `AnalysisService` 上的 `@QuotaCheck`（`QuotaAspect` 已删除）。
- 扣费逻辑在 **`CreditBillingService`** / **`CreditService`**；**禁止**在带 `@CreditCheck` 的方法内 `this.xxx()` 自调用。
- `@RequirePro`（Order 10）先于 `@CreditCheck`（Order 20）：Agent/SQL/PDF 须 Pro 未过期，再扣免费次数或积分。
- `PlanService.isPro()`：须 `plan_type=pro` **且** `expire_at` 为空或未过期。

### Java 调 AI 与 Token 日志

- **必须** `AiServiceClient.postJson`；每次调用前 **`AiUsageHolder.clear()`**，避免线程池串数据。
- AI 响应根节点 `usage` → `AiUsageHolder` → `CreditAspect` → `AiUsageLogService`。
- ai-service：`analyzer`、`/report/generate`、Agent `graph`/`sql_agent` 均返回 `usage`；多轮 Agent 在 `nodes._add_usage` 累加 `total_usage`。

### 微信支付

- 下单：`WechatPayService.createNativePay`；未启用时 `codeUrl` 为 mock 链接。
- 回调：`WechatPayController` — 验签 → 仅处理 `TRANSACTION.SUCCESS` + `trade_state=SUCCESS` → 校验金额 → `PaymentFulfillmentService`。
- 幂等：`PaymentOrderMapper.markPaidIfPending`（`WHERE status='PENDING'`），已 PAID 直接返回。
- 履约后：`userProfileService.evictUserCache`（`@Cacheable` 的 `/user/me`）。

### 前端

| 路径 | 说明 |
|------|------|
| `/dashboard/billing` | 钱包、商品、流水 |
| `/dashboard/billing/pay/:orderNo` | 二维码；2s 轮询；mock 支付 |

- `MainLayout`：`provide('refreshPlan')`；顶栏显示 `balance`、充值按钮。
- **支付成功**：`BillingPayPage` 调用 `refreshPlan()` + 跳转 billing；`BillingPage` `refreshAll()` 刷新钱包与流水（`sessionStorage billing_need_refresh`）。
- `request.js`：`code===402` 或 `status===402` → 弹窗引导 `/dashboard/billing`。

### 仍须遵守（agents4 / agents3 / AGENTS）

- `AiServiceClient` + 路径 `replace('\\', '/')`。
- `ReportController` 路由顺序：`by-file` → `list` → `export/pdf` → `task/{taskId}` → `{reportId}`。
- `Analysis.vue` Markdown 按行解析。
- 异步分析仍走 `AnalysisService.runAnalysis()`（含 `@CreditCheck`）。

## 已踩坑与处理（第五阶段，勿重复排查）

| 现象 | 原因 | 处理 |
|------|------|------|
| 支付成功积分不更新 | 顶栏只 onMounted 拉 `/user/me` | 支付成功调 `refreshPlan()` + billing `refreshAll()` |
| `ai_usage_logs` token 全 0 | 未传 usage 或 ThreadLocal 串数据 | ai-service 返回 usage；`postJson` 开头 `clear()` |
| 伪造微信回调 | 旧版明文 notify | `WECHAT_PAY_ENABLED=false` → 403；启用后验签+解密 |
| 重复发货 | 并发回调 | `markPaidIfPending` + 已 PAID 跳过 |
| 非成功事件误发货 | 未校验 event/trade_state | 仅 `TRANSACTION.SUCCESS` + `SUCCESS` |
| 402 未引导充值 | 前端未处理 | `request.js` MessageBox → billing |
| 本地无法真回调 | notify 要公网 HTTPS | 开发用 `mock-pay` |
| Pro 仍显示无限次 | 旧逻辑 | Pro 仅提高 `daily_free_quota`，不再跳过额度 |

## 阶段检验清单

### 第五阶段（已完成）

- [x] 积分钱包 + 流水 + 注册赠送
- [x] `@CreditCheck` 替换 `@QuotaCheck`；失败退款
- [x] 微信 Native 下单 + 回调验签解密 + 幂等履约
- [x] 开发 mock 支付 + 商品/账单 Web 页
- [x] `ai_usage_logs` + ai-service `usage` 字段
- [x] Pro `expire_at` + 每日定时降级
- [x] 支付成功后刷新顶栏积分与账单页
- [x] `DEMO_UPGRADE_ENABLED` 控制演示升级

### 可选后续

- [ ] 前端分析页展示「本次消耗 X 积分」
- [ ] 分析页接入 `async-run` 进度条（agents4 遗留）
- [ ] 生产全量微信沙箱/正式联调；关闭 mock-pay
- [ ] 对象存储替代本机 D 盘上传目录

## 新会话推荐开场白

```
继续维护 E-Commerce AI Operations Agent 第五阶段（D 盘，积分+微信支付）。
请先读 @agents5.md（或 @agents4.md）和 @.env.example，
确认 backend:8080、frontend:5173、ai-service:8000；
改 .env 后已保存并重启 backend。
我的需求是：________
不要重做登录/限流/忘记密码/积分扣费/账单支付/微信验签 主流程，除非我明确要求。
```

## 安全提醒

- 勿将 `.env`、`DEEPSEEK_API_KEY`、JWT、**微信 APIv3 密钥**、**apiclient_key.pem** 提交 Git。
- 生产：`WECHAT_PAY_ENABLED=true`、`BILLING_MOCK_PAY_ENABLED=false`、`DEMO_UPGRADE_ENABLED=false`。
- `WECHAT_NOTIFY_URL` 须公网 HTTPS，与商户平台配置一致。
- 限流仍按 IP；支付/下单接口已 `@RateLimit`。

## 相关文档

| 文档 | 说明 |
|------|------|
| `AGENTS.md` | MVP |
| `agents2.md` | 多 Agent / SQL |
| `agents3.md` | 套餐 / Dashboard / 租户 |
| `agents4.md` | 限流 / 邮件 / 异步 / Swagger |
| `agents5.md` | 本文件（积分 + 微信支付） |
| `agents6.md` | 第六阶段：监管后台 + UI 主题 |
| `第四阶段_web开发手册.md` | 第五阶段产品与分步开发（手册标题为历史命名） |
| `.env.example` | 含 `WECHAT_*`、`BILLING_*` |

---

*最后更新：第五阶段（积分制、微信 Native、Token 日志、账单页、支付刷新、回调验签）完成后的维护说明。*
