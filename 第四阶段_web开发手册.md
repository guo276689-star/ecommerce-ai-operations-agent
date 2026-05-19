# AI 电商运营分析 Agent
第五阶段（Web 商业化上线）：积分制 + 微信扫码支付
Phase 5 · Web Commercial Launch (Credits + WeChat Native Pay)

> **前置条件**：已完成 `agents3.md`（套餐/租户/Dashboard）、`agents4.md`（限流/邮件/异步/事务）。  
> **本手册范围**：仅 **Web 端**（Vue3 + Spring Boot），**微信 Native 扫码支付**；小程序二期另做。  
> **配套 AI 上下文**：开发时建议同时 `@agents4.md`、`@.env.example`。

---

## 阶段目标

1. 用 **积分（运营币）** 替代「Pro 无限次分析」，控制 DeepSeek 成本。  
2. 支持 **个人充值积分**（微信支付扫码）与 **Pro 月/年套餐**（赠送积分 + 每日免费次数）。  
3. Web 端完整 **账单 / 充值 / 订阅** 流程，生产环境关闭演示接口 `POST /api/user/upgrade`。  
4. 后台记录 **AI Token 用量**，用于定价校准与毛利分析。

**阶段完成检验（5 条）**

- [ ] 免费用户：每日少量免费次数用尽后，提示充值或购买 Pro，扣费逻辑正确  
- [ ] 充值：Web 展示付款码 → 微信扫码支付成功 → 积分到账 + 流水可查  
- [ ] Pro：支付成功 → `expire_at` 生效 → 赠送积分 + 每日免费次数高于免费版  
- [ ] 分析/报告/多 Agent/SQL 在扣费失败时 **不调用 AI**（事务或先校验后调用）  
- [ ] 生产配置：`upgrade` 演示接口不可用；支付回调验签；`.env` 无密钥提交 Git  

---

## 使用工具

| 工具 | 用途 |
|------|------|
| **Cursor** | 表结构、Billing/Credit 服务、微信支付、Vue 账单页 |
| **微信商户平台** | 申请 Native 支付、配置回调 URL、API 证书 |
| **Claude / Cursor** | 定价策略、积分档位、协议文案提纲 |

---

## 一、产品与计费模型（定稿后再写代码）

### 1.1 两套获取方式

| 方式 | 用户感知 | 系统行为 |
|------|----------|----------|
| **积分充值** | ¥10 买 100 积分，随用随扣 | `payment_orders` → 回调 → `credit_ledger` 入账 |
| **Pro 套餐** | ¥29/月，更划算 | 订阅 `subscriptions` + 一次性赠送积分 + 提高 `daily_free_quota` |

### 1.2 建议默认定价（可改 `plan_products` 表或 yml）

| 项目 | 免费版 | Pro 月付 |
|------|--------|----------|
| 每日免费分析次数 | 1 次（不扣积分） | 3 次（不扣积分） |
| 赠送积分 | 注册送 20（可选） | 开通送 500 |
| 扣费：基础分析 | 10 积分/次 | 同上（或 8 折 configurable） |
| 扣费：生成报告 | 15 积分/次 | 同上 |
| 扣费：多 Agent | 25 积分/次 | 仅 Pro 可用（`@RequirePro` 保留） |
| 扣费：SQL Agent | 20 积分/次 | 仅 Pro 可用 |
| 扣费：PDF 导出 | 5 积分/次 | 仅 Pro 可用 |

> **首期对用户展示「按次扣积分」**；后台 `ai_usage_logs` 记录真实 `prompt_tokens` / `completion_tokens`，用于核算成本，不必首期就对用户展示 Token。

### 1.3 扣费顺序（统一规则）

```
请求进入 @CreditCheck
  → 1) 是否 Pro 且未过期？（权益功能门禁）
  → 2) 今日免费次数是否剩余？（Redis quota:{userId}:{date}）
  → 3) 是 → 消耗免费次数，return
  → 4) 否 → 钱包积分是否 ≥ cost？
  → 5) 是 → 预扣/实扣积分 + 写 ledger
  → 6) 否 → 402/403 + 前端引导 /dashboard/billing
```

AI 调用**失败后**要 **退回积分**（或采用「先冻结再确认」两阶段扣费）。

---

## 二、数据库设计

在 `backend/src/main/resources/schema.sql` 追加（`DatabaseInitializer` 启动执行）。

### 2.1 钱包与流水

```sql
-- 用户积分余额（以流水为准，余额字段便于查询）
CREATE TABLE IF NOT EXISTS user_wallet (
    user_id     BIGINT PRIMARY KEY REFERENCES users(id),
    balance     INT NOT NULL DEFAULT 0,          -- 当前积分余额
    updated_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 积分流水：充值、消费、赠送、退款、调整
CREATE TABLE IF NOT EXISTS credit_ledger (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    delta       INT NOT NULL,                    -- 正入账负出账
    balance_after INT NOT NULL,
    biz_type    VARCHAR(32) NOT NULL,            -- RECHARGE|CONSUME|GIFT|REFUND|ADJUST
    biz_id      VARCHAR(64),                     -- 关联 order_no / analysis_id 等
    remark      VARCHAR(256),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_credit_ledger_user ON credit_ledger(user_id, created_at DESC);
```

### 2.2 支付订单

```sql
CREATE TABLE IF NOT EXISTS payment_orders (
    id              BIGSERIAL PRIMARY KEY,
    order_no        VARCHAR(64) NOT NULL UNIQUE,  -- 商户订单号
    user_id         BIGINT NOT NULL REFERENCES users(id),
    product_type    VARCHAR(32) NOT NULL,         -- CREDIT_PACK | PRO_MONTH | PRO_YEAR
    product_id      VARCHAR(32),                  -- 如 pack_100 / pro_monthly
    amount_fen      INT NOT NULL,                 -- 金额（分）
    credits_granted INT DEFAULT 0,                -- 本单应发积分
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING',  -- PENDING|PAID|CLOSED|REFUND
    wx_prepay_id    VARCHAR(128),
    wx_transaction_id VARCHAR(64),
    paid_at         TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_payment_orders_user ON payment_orders(user_id, created_at DESC);
```

### 2.3 订阅（Pro）

```sql
-- user_plan 已有 plan_type；建议追加列：
-- ALTER TABLE user_plan ADD COLUMN expire_at TIMESTAMP;
-- ALTER TABLE user_plan ADD COLUMN daily_free_quota INT DEFAULT 1;

CREATE TABLE IF NOT EXISTS subscriptions (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    plan_code   VARCHAR(32) NOT NULL,             -- pro_monthly / pro_yearly
    start_at    TIMESTAMP NOT NULL,
    expire_at   TIMESTAMP NOT NULL,
    order_no    VARCHAR(64) REFERENCES payment_orders(order_no),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
```

### 2.4 AI 用量（成本核算）

```sql
CREATE TABLE IF NOT EXISTS ai_usage_logs (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT NOT NULL,
    action            VARCHAR(32) NOT NULL,       -- ANALYZE|REPORT|AGENT_QUERY|AGENT_SQL
    file_id           BIGINT,
    prompt_tokens     INT DEFAULT 0,
    completion_tokens INT DEFAULT 0,
    credits_charged   INT DEFAULT 0,
    estimated_cost_fen INT DEFAULT 0,             -- 可选：内部成本分
    created_at        TIMESTAMP NOT NULL DEFAULT NOW()
);
```

### 2.5 商品配置（可选）

```sql
CREATE TABLE IF NOT EXISTS plan_products (
    product_id      VARCHAR(32) PRIMARY KEY,
    product_type    VARCHAR(32) NOT NULL,
    title           VARCHAR(128) NOT NULL,
    price_fen       INT NOT NULL,
    credits         INT DEFAULT 0,
    pro_days        INT DEFAULT 0,
    daily_free_bonus INT DEFAULT 0,
    enabled         BOOLEAN DEFAULT TRUE,
    sort_order      INT DEFAULT 0
);

-- 示例数据
INSERT INTO plan_products (product_id, product_type, title, price_fen, credits, pro_days, daily_free_bonus) VALUES
('pack_100',  'CREDIT_PACK', '100积分', 1000, 100, 0, 0),
('pack_500',  'CREDIT_PACK', '500积分', 4500, 500, 0, 0),
('pro_monthly','PRO_MONTH', 'Pro月卡', 2900, 500, 30, 3),
('pro_yearly', 'PRO_YEAR',  'Pro年卡', 29900, 6000, 365, 3)
ON CONFLICT (product_id) DO NOTHING;
```

---

## 三、环境变量（`.env` / `.env.example`）

```env
# ----- 微信支付（Native 扫码）-----
WECHAT_PAY_ENABLED=false
WECHAT_APP_ID=wx________________
WECHAT_MCH_ID=________________
WECHAT_API_V3_KEY=________________
WECHAT_MERCHANT_SERIAL_NO=________________
# 商户私钥 apiclient_key.pem 绝对路径（D 盘）
WECHAT_PRIVATE_KEY_PATH=D:/ecommerce-agent-data/certs/apiclient_key.pem
# 支付结果回调（公网 HTTPS，生产必填）
WECHAT_NOTIFY_URL=https://your-domain.com/api/billing/wechat/notify

# ----- 计费 -----
BILLING_CREDITS_PER_YUAN=10
# 演示 upgrade 仅开发环境
DEMO_UPGRADE_ENABLED=false
```

**注意**：修改 `.env` 后 **保存并重启 backend**（`DotenvLoader` 规则见 `agents4.md`）。

---

## 四、后端架构（Spring Boot）

### 4.1 包结构建议

```
com.ecommerce.agent/
├── billing/
│   ├── BillingController.java      # 下单、查单、商品列表
│   ├── WechatPayController.java    # 回调 notify（无 JWT）
│   ├── WechatPayService.java       # 签名、Native 下单、验签
│   ├── PaymentOrderService.java
│   └── SubscriptionService.java
├── credit/
│   ├── CreditService.java          # 余额、扣费、退款
│   ├── CreditLedgerService.java
│   ├── CreditAspect.java           # @CreditCheck
│   └── annotation/CreditCheck.java
├── entity/mapper ...               # 新表对应类
└── scheduler/
    └── SubscriptionExpireScheduler.java  # 过期降级
```

### 4.2 核心 API（Web）

| 方法 | 路径 | 认证 | 说明 |
|------|------|------|------|
| GET | `/api/billing/products` | JWT | 积分包 + Pro 商品列表 |
| GET | `/api/billing/wallet` | JWT | 余额、今日免费剩余、Pro 到期日 |
| GET | `/api/billing/ledger?page=` | JWT | 积分流水 |
| POST | `/api/billing/orders` | JWT | body: `{ productId }` → 创建订单 + **code_url** 二维码链接 |
| GET | `/api/billing/orders/{orderNo}` | JWT | 轮询订单状态（PENDING/PAID） |
| POST | `/api/billing/wechat/notify` | **无 JWT，验签** | 微信回调 |
| GET | `/api/billing/orders/history` | JWT | 支付历史 |

**下线（生产）**：`POST /api/user/upgrade` → `@ConditionalOnProperty(DEMO_UPGRADE_ENABLED=true)` 或删除。

**WebConfig** 回调排除 JWT：

```text
/api/billing/wechat/notify
```

### 4.3 微信支付 Native 流程（Web 扫码）

```text
前端 POST /api/billing/orders { productId: "pack_100" }
  → 后端生成 order_no，调微信 v3 /pay/transactions/native
  → 返回 { orderNo, codeUrl }  // codeUrl 用于生成二维码

前端用 qrcode 库展示 codeUrl（如 qrcode.vue / qr-code-styling）
  → 用户微信扫一扫付款

微信 POST /api/billing/wechat/notify（加密资源）
  → 验签 + 解密 → 幂等更新 payment_orders=PAID
  → @Transactional：
       - credit_ledger 入账（充值包）
       - 或 subscriptions + user_plan.pro + expire_at + 赠送积分

前端轮询 GET /api/billing/orders/{orderNo} 每 2s，PAID 后跳转成功页、刷新钱包
```

**依赖建议**（`pom.xml`）：

- 官方微信：`com.github.wechatpay-apiv3:wechatpay-java`（按官方文档版本）  
- 或成熟封装（需评估维护度）；**禁止**把 API v3 密钥写进前端。

### 4.4 `@CreditCheck` 替换策略

| 原注解 | 调整 |
|--------|------|
| `@QuotaCheck` on `runAnalysis` | 改为 `@CreditCheck(action = ANALYZE, cost = 10)`，内部先扣每日免费再扣积分 |
| `@RequirePro` on Agent/SQL/PDF | **保留**；Pro 过期后即使有积分也不可用（或配置为「仅 Pro」） |

`CreditAspect` 与 `QuotaAspect` **不要** `this.xxx()` 自调用；消费逻辑放 `CreditService`，分析仍用 `ObjectProvider<AnalysisService>`。

### 4.5 AI 用量回写

- `AiServiceClient` 解析 FastAPI 响应中的 `usage`（若无则在 ai-service 统一返回 `usage` 字段）。  
- 每次 AI 成功后写 `ai_usage_logs`；扣费金额与日志在同一事务或可靠消息中完成。

### 4.6 定时任务

```java
@Scheduled(cron = "0 5 0 * * ?")  // 每日 00:05
// SubscriptionExpireScheduler：expire_at < now() → plan_type=free，daily_free_quota=1，发邮件（可选）
```

---

## 五、前端架构（Vue3 Web）

### 5.1 路由

| 路径 | 页面 | 说明 |
|------|------|------|
| `/dashboard/billing` | `BillingPage.vue` | 钱包余额、充值、买 Pro、流水 |
| `/dashboard/billing/pay/:orderNo` | `BillingPayPage.vue` | 展示二维码 + 轮询支付结果 |

`MainLayout.vue` 顶栏增加：**积分余额**、**充值** 入口（替代单一「升级 Pro」按钮）。

### 5.2 页面要点

**BillingPage.vue**

- 卡片：当前积分、Pro 状态、到期日、今日免费 `剩余/总额`  
- 商品列表：`GET /api/billing/products` → 积分包 / Pro 月年卡  
- 流水表格：`GET /api/billing/ledger`  
- 点击购买 → `POST /api/billing/orders` → `router.push` 支付页  

**BillingPayPage.vue**

- 将 `codeUrl` 渲染为二维码（推荐 `qrcode` npm 包）  
- `setInterval` 轮询订单状态，PAID 后 `ElMessage.success` + 刷新 wallet + 返回 billing  
- 超时 5 分钟提示关闭订单（后端可将 PENDING 超时置 CLOSED，可选）  

### 5.3 全局拦截（`request.js`）

- 新增业务码 **402** 或 **40301**：积分不足 → `ElMessageBox` 引导 `/dashboard/billing`  
- 与现有套餐 403 提示区分文案  

### 5.4 分析页 / Dashboard

- 操作前展示「本次将消耗 XX 积分」或「使用今日免费次数」  
- Pro 锁图标保留；点击未订阅 Pro 的 Agent → 引导购买 Pro，不仅是积分  

---

## 六、分步开发（Cursor Prompt 模板）

### Step 1 · 数据库与钱包服务

📌 Cursor：

> 在本项目 Spring Boot 中实现积分钱包：
> 1. 在 schema.sql 增加 user_wallet、credit_ledger、payment_orders、subscriptions、ai_usage_logs、plan_products（见第四阶段_web开发手册）
> 2. 实现 CreditService：getBalance、addCredits、consumeCredits（乐观锁或 SELECT FOR UPDATE）
> 3. 每笔变动写 credit_ledger，更新 user_wallet.balance
> 4. 注册成功可选赠送 20 积分（配置开关）
> 请生成 Entity、Mapper、Service，遵守现有 MyBatis Plus 与多租户约定（wallet 按 user_id）。

### Step 2 · @CreditCheck 与免费次数

📌 Cursor：

> 实现积分扣费 AOP：
> 1. 注解 @CreditCheck(action, cost)
> 2. 先检查 user_plan 的 daily_free_quota 与 Redis quota:{userId}:{date}
> 3. 有免费次数则 consumeQuota，不扣积分
> 4. 无免费次数则 CreditService.consumeCredits
> 5. 替换 AnalysisService.runAnalysis 上的 @QuotaCheck
> 6. 余额不足抛 402 及明确 message
> 请参考现有 QuotaAspect、QuotaService，勿使用 this 自调用。

### Step 3 · 微信 Native 下单与回调

📌 Cursor：

> 实现微信支付 Native（扫码）：
> 1. WechatPayService：加载 .env 商户配置，调用 v3 native 下单，返回 code_url
> 2. BillingController：POST /api/billing/orders、GET /api/billing/orders/{orderNo}
> 3. WechatPayController：POST /api/billing/wechat/notify，验签、幂等、更新 PAID
> 4. 充值包：增加积分；Pro：写 subscriptions、更新 user_plan.expire_at、赠送积分
> 5. WebConfig 排除 notify 的 JWT；生产关闭 POST /api/user/upgrade
> 密钥只从环境变量读取，勿提交 Git。

### Step 4 · 前端账单与扫码页

📌 Cursor：

> Vue3 实现 Web 商业化页面：
> 1. /dashboard/billing 钱包、商品列表、流水
> 2. /dashboard/billing/pay/:orderNo 显示微信支付二维码（codeUrl），轮询订单状态
> 3. MainLayout 顶栏显示积分余额与充值入口
> 4. request.js 处理积分不足错误码，引导 billing
> 5. 使用 Element Plus，风格与现有 Dashboard 一致
> API 前缀 /api，代理到 8080。

### Step 5 · AI 用量日志与 Pro 过期任务

📌 Cursor：

> 1. AiServiceClient 或 AnalysisService 在 AI 调用成功后写入 ai_usage_logs（tokens、credits_charged）
> 2. 若 FastAPI 无 usage 字段，在 ai-service 分析/报告响应中增加 usage
> 3. SubscriptionExpireScheduler 每日降级过期 Pro
> 4. 可选：MailNotificationService 发送 Pro 即将过期邮件

---

## 七、与现有模块关系

| 模块 | 本阶段改动 |
|------|------------|
| `user_plan` | 增加 `expire_at`、`daily_free_quota`；Pro 不再「无限次」 |
| `QuotaService` | 仅负责 **每日免费次数** |
| `PlanService.upgradeToPro` | 生产禁用，改支付回调 |
| `ProPlanAspect` | 仍校验 Pro 未过期 |
| `agents4` 异步分析 | 异步任务开始前同样 `@CreditCheck` |
| 邮件 | 充值成功、Pro 开通/即将过期（复用 MAIL_*） |

---

## 八、上线检查清单（Web + 国内）

### 8.1 商户与服务器

- [ ] 企业主体 + 微信商户号（Native 支付已开通）  
- [ ] 域名 **HTTPS** + ICP 备案  
- [ ] `WECHAT_NOTIFY_URL` 公网可访问，且为 **POST** 白名单  
- [ ] 证书 `apiclient_key.pem` 放 D 盘，路径写入 `.env`  

### 8.2 安全

- [ ] 支付回调 **验签** + `order_no` **幂等**  
- [ ] `DEMO_UPGRADE_ENABLED=false`  
- [ ] JWT_SECRET、微信密钥、DeepSeek Key 仅 `.env`  
- [ ] 充值/回调接口 `@RateLimit`（防刷）  

### 8.3 法律与产品

- [ ] 用户协议、隐私政策、**积分不可退款/过期规则**（页面勾选）  
- [ ] 定价页说明：免费次数、积分扣费表、Pro 权益  
- [ ] 客服联系方式  

### 8.4 运维

- [ ] PostgreSQL / Redis 定期备份  
- [ ] 上传目录由本机 D 盘迁到 **对象存储**（第二期，可选）  
- [ ] Actuator + 日志告警（支付失败率、AI 错误率）  

---

## 九、Web vs 小程序（本期不做，备查）

| 能力 | Web（本期） | 小程序（二期） |
|------|-------------|----------------|
| 支付 | Native **扫码** code_url | wx.requestPayment |
| 上传 CSV | ✅ 主场景 | 弱，可只做查看 |
| 登录 | 账号密码 + 邮箱 | 微信 openid |
| 审核 | 无 | 微信类目审核 |

二期小程序建议：**只看 Dashboard/报告 + 充值**，分析上传仍跳转 Web。

---

## 十、建议排期（约 3～4 周）

| 周 | 内容 |
|----|------|
| 第 1 周 | Step 1～2：表结构、钱包、@CreditCheck、下线无限 Pro 逻辑 |
| 第 2 周 | Step 3：微信下单 + 回调（沙箱） |
| 第 3 周 | Step 4：前端 billing + 扫码页 + 全局提示 |
| 第 4 周 | Step 5、沙箱联调、生产配置、协议页、压测扣费与回调幂等 |

---

## 相关文档

| 文档 | 说明 |
|------|------|
| `agents4.md` | 第四阶段技术底座（限流、邮件、异步） |
| `agents3.md` | 套餐、租户、Dashboard |
| `第三阶段_商业化准备手册.md` | 原 Pro/日报/PDF（已被本手册升级计费模型） |
| `.env.example` | 追加 `WECHAT_*`、`DEMO_UPGRADE_ENABLED` |

---

## 新会话推荐开场白

```
继续 E-Commerce AI Operations Agent Web 商业化（积分+微信扫码）。
请先读 @第四阶段_web开发手册.md @agents4.md @.env.example。
backend:8080 frontend:5173，勿重做 agents4 已完成的限流/邮件/事务。
当前任务：________
```

---

*最后更新：Web 商业化方案（积分制 + 微信 Native 扫码 + Pro 订阅）开发手册 v1.0。*
