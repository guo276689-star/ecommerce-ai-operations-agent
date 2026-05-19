# E-Commerce AI Operations Agent

AI 驱动的电商运营分析平台：上传订单/竞品 CSV → 数据分析与图表 → 运营日报 → 多 Agent / SQL → 积分与监管后台。

## 技术栈

| 层级 | 技术 |
|------|------|
| 前端 | Vue 3、Vite、Element Plus、ECharts |
| 后端 | Spring Boot 3.2、MyBatis Plus、JWT、PostgreSQL、Redis |
| AI | FastAPI、Pandas、LangGraph、DeepSeek |

## 快速开始

### 1. 克隆与配置

```powershell
git clone https://github.com/<你的用户名>/<仓库名>.git
cd <仓库名>
copy .env.example .env
# 编辑 .env：至少填写 DEEPSEEK_API_KEY，并按本机修改路径与数据库密码
```

### 2. 基础设施

需 PostgreSQL（:5432）与 Redis（:6379）。可使用 Docker：

```powershell
docker compose up -d
```

数据目录默认在 `D:/ecommerce-agent-data`（见 `.env` 中 `DATA_ROOT`、`UPLOAD_DIR`），可按需改为其他盘符。

### 3. 启动服务（顺序）

```powershell
# AI 服务 :8000
cd ai-service
pip install -r requirements.txt
python -m uvicorn main:app --host 0.0.0.0 --port 8000
# 验证 http://localhost:8000/health

# 后端 :8080
cd backend
mvn spring-boot:run

# 前端 :5173
cd frontend
npm install
npm run dev
```

浏览器访问：<http://localhost:5173>

改 `.env` 后须重启 **backend**；改 `DEEPSEEK_API_KEY` 后须额外重启 **ai-service**。

## 示例数据

- `sample-data/orders_sample.csv` — 自营订单示例
- `sample-data/competitor_sample.csv` — 竞品快照示例
- 前端模板：`frontend/public/competitor_template.csv`

## 文档

| 文件 | 说明 |
|------|------|
| [Agent_all.md](./Agent_all.md) | **全阶段总览（推荐先读）** |
| [AGENTS.md](./AGENTS.md) | MVP 阶段 |
| `agents2.md` ~ `agents7.md` | 各阶段细节 |
| [.env.example](./.env.example) | 环境变量模板 |
| [GITHUB_UPLOAD_CHECKLIST.md](./GITHUB_UPLOAD_CHECKLIST.md) | 上传 GitHub 检查清单 |

## 安全提醒

- **不要**将 `.env`、API Key、微信私钥、真实管理员密码提交到 Git。
- 生产环境请关闭 `BILLING_MOCK_PAY_ENABLED`、`DEMO_UPGRADE_ENABLED`，并更换 `JWT_SECRET`。

## License

私有/比赛项目请按团队要求自行标注许可证。
