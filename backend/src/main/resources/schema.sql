CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(64) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    email VARCHAR(128),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 第六阶段：监管后台
ALTER TABLE users ADD COLUMN IF NOT EXISTS role VARCHAR(16) NOT NULL DEFAULT 'USER';
ALTER TABLE users ADD COLUMN IF NOT EXISTS status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE users ADD COLUMN IF NOT EXISTS last_login_at TIMESTAMP;

CREATE TABLE IF NOT EXISTS admin_audit_logs (
    id          BIGSERIAL PRIMARY KEY,
    admin_id    BIGINT NOT NULL REFERENCES users(id),
    action      VARCHAR(64) NOT NULL,
    target_type VARCHAR(32),
    target_id   VARCHAR(64),
    detail_json TEXT,
    ip          VARCHAR(45),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_admin_audit_created ON admin_audit_logs(created_at DESC);

CREATE TABLE IF NOT EXISTS credit_redemption_codes (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(32) NOT NULL UNIQUE,
    credits         INT NOT NULL,
    batch_no        VARCHAR(32) NOT NULL,
    status          VARCHAR(16) NOT NULL DEFAULT 'UNUSED',
    valid_from      TIMESTAMP,
    valid_until     TIMESTAMP,
    redeemed_by     BIGINT REFERENCES users(id),
    redeemed_at     TIMESTAMP,
    created_by      BIGINT NOT NULL REFERENCES users(id),
    remark          VARCHAR(256),
    created_at      TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_redemption_batch ON credit_redemption_codes(batch_no);
CREATE INDEX IF NOT EXISTS idx_redemption_status ON credit_redemption_codes(status, valid_until);

CREATE TABLE IF NOT EXISTS uploaded_files (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    original_name VARCHAR(255) NOT NULL,
    stored_name VARCHAR(255) NOT NULL,
    file_path VARCHAR(512) NOT NULL,
    file_size BIGINT,
    uploaded_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS analysis_results (
    id BIGSERIAL PRIMARY KEY,
    file_id BIGINT NOT NULL UNIQUE,
    summary TEXT,
    metrics_json TEXT,
    suggestions_json TEXT,
    chart_data_json TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reports (
    id BIGSERIAL PRIMARY KEY,
    file_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    date_from DATE,
    date_to DATE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 第二阶段：SQL Agent 查询用订单表（示例数据，启动时幂等插入）
CREATE TABLE IF NOT EXISTS orders (
    order_id VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(64) NOT NULL,
    product_name VARCHAR(255) NOT NULL,
    amount NUMERIC(14, 2) NOT NULL,
    quantity INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    file_id BIGINT,
    owner_user_id BIGINT
);

CREATE INDEX IF NOT EXISTS idx_orders_created_at ON orders(created_at);
CREATE INDEX IF NOT EXISTS idx_orders_product_name ON orders(product_name);
CREATE INDEX IF NOT EXISTS idx_orders_file_id ON orders(file_id);
CREATE INDEX IF NOT EXISTS idx_orders_owner_user_id ON orders(owner_user_id);

ALTER TABLE orders ADD COLUMN IF NOT EXISTS file_id BIGINT;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS owner_user_id BIGINT;

-- 第三阶段：套餐与自动日报
CREATE TABLE IF NOT EXISTS user_plan (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    plan_type VARCHAR(16) NOT NULL DEFAULT 'free',
    daily_limit INT NOT NULL DEFAULT 1,
    used_today INT NOT NULL DEFAULT 0,
    reset_date DATE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS daily_reports (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    report_date DATE NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id, report_date)
);

CREATE INDEX IF NOT EXISTS idx_daily_reports_user_date ON daily_reports(user_id, report_date);

-- 第五阶段：积分钱包与商业化
ALTER TABLE user_plan ADD COLUMN IF NOT EXISTS expire_at TIMESTAMP;
ALTER TABLE user_plan ADD COLUMN IF NOT EXISTS daily_free_quota INT DEFAULT 1;

CREATE TABLE IF NOT EXISTS user_wallet (
    user_id     BIGINT PRIMARY KEY REFERENCES users(id),
    balance     INT NOT NULL DEFAULT 0,
    updated_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS credit_ledger (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    delta       INT NOT NULL,
    balance_after INT NOT NULL,
    biz_type    VARCHAR(32) NOT NULL,
    biz_id      VARCHAR(64),
    remark      VARCHAR(256),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_credit_ledger_user ON credit_ledger(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS payment_orders (
    id              BIGSERIAL PRIMARY KEY,
    order_no        VARCHAR(64) NOT NULL UNIQUE,
    user_id         BIGINT NOT NULL REFERENCES users(id),
    product_type    VARCHAR(32) NOT NULL,
    product_id      VARCHAR(32),
    amount_fen      INT NOT NULL,
    credits_granted INT DEFAULT 0,
    status          VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    wx_prepay_id    VARCHAR(128),
    wx_transaction_id VARCHAR(64),
    paid_at         TIMESTAMP,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_payment_orders_user ON payment_orders(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS subscriptions (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    plan_code   VARCHAR(32) NOT NULL,
    start_at    TIMESTAMP NOT NULL,
    expire_at   TIMESTAMP NOT NULL,
    order_no    VARCHAR(64),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ai_usage_logs (
    id                BIGSERIAL PRIMARY KEY,
    user_id           BIGINT NOT NULL,
    action            VARCHAR(32) NOT NULL,
    file_id           BIGINT,
    prompt_tokens     INT DEFAULT 0,
    completion_tokens INT DEFAULT 0,
    credits_charged   INT DEFAULT 0,
    estimated_cost_fen INT DEFAULT 0,
    created_at        TIMESTAMP NOT NULL DEFAULT NOW()
);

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

-- 第七阶段：店铺档案、工作台信号、竞品快照
CREATE TABLE IF NOT EXISTS shop_profiles (
    id           BIGSERIAL PRIMARY KEY,
    user_id      BIGINT NOT NULL REFERENCES users(id),
    name         VARCHAR(128) NOT NULL,
    platform     VARCHAR(32),
    profile_type VARCHAR(16) NOT NULL,
    note         VARCHAR(512),
    created_at   TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_shop_profiles_user ON shop_profiles(user_id, profile_type);

ALTER TABLE uploaded_files ADD COLUMN IF NOT EXISTS shop_id BIGINT REFERENCES shop_profiles(id);
ALTER TABLE uploaded_files ADD COLUMN IF NOT EXISTS data_kind VARCHAR(24) NOT NULL DEFAULT 'OWN_ORDERS';

CREATE TABLE IF NOT EXISTS competitor_items (
    id             BIGSERIAL PRIMARY KEY,
    file_id        BIGINT NOT NULL REFERENCES uploaded_files(id) ON DELETE CASCADE,
    user_id        BIGINT NOT NULL,
    shop_id        BIGINT NOT NULL REFERENCES shop_profiles(id),
    product_name   VARCHAR(255) NOT NULL,
    price          NUMERIC(14, 2),
    sales_est      INT,
    rank_note      VARCHAR(128),
    snapshot_date  DATE NOT NULL,
    raw_json       TEXT,
    created_at     TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_competitor_items_shop ON competitor_items(shop_id, snapshot_date DESC);

CREATE TABLE IF NOT EXISTS workbench_signals (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    shop_id     BIGINT REFERENCES shop_profiles(id),
    signal_type VARCHAR(32) NOT NULL,
    level       VARCHAR(16) NOT NULL,
    title       VARCHAR(256) NOT NULL,
    content     TEXT,
    ref_type    VARCHAR(32),
    ref_id      VARCHAR(64),
    read_at     TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_workbench_signals_user ON workbench_signals(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS user_notifications (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT NOT NULL REFERENCES users(id),
    category    VARCHAR(32) NOT NULL,
    title       VARCHAR(256) NOT NULL,
    body        TEXT,
    link_path   VARCHAR(256),
    read_at     TIMESTAMP,
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_user_notifications_user ON user_notifications(user_id, created_at DESC);

INSERT INTO plan_products (product_id, product_type, title, price_fen, credits, pro_days, daily_free_bonus, sort_order) VALUES
('pack_100',  'CREDIT_PACK', '100积分', 1000, 100, 0, 0, 1),
('pack_500',  'CREDIT_PACK', '500积分', 4500, 500, 0, 0, 2),
('pro_monthly','PRO_MONTH', 'Pro月卡', 2900, 500, 30, 3, 3),
('pro_yearly', 'PRO_YEAR',  'Pro年卡', 29900, 6000, 365, 3, 4)
ON CONFLICT (product_id) DO NOTHING;
