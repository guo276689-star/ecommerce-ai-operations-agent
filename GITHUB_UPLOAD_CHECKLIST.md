# GitHub 上传检查清单

上传前逐项勾选；上传后用「他人 clone 验证」确认仓库可独立运行。

---

## 一、必须提交（会上传）

| 类别 | 路径 | 说明 |
|------|------|------|
| 后端源码 | `backend/src/` | Java 业务代码 |
| 后端配置 | `backend/pom.xml` | Maven 依赖 |
| 数据库脚本 | `backend/src/main/resources/schema.sql` | 表结构 |
| 前端源码 | `frontend/src/` | Vue 页面与 API |
| 前端配置 | `frontend/package.json`、`frontend/vite.config.js`、`frontend/index.html` 等 | 不含 `node_modules` |
| 静态资源 | `frontend/public/` | 含竞品 CSV 模板 |
| AI 服务 | `ai-service/*.py`、`ai-service/agents/`、`ai-service/tests/` | 不含 `__pycache__`、`.venv` |
| AI 依赖 | `ai-service/requirements.txt` | |
| 示例数据 | `sample-data/` | 脱敏示例 CSV |
| 脚本 | `scripts/` | 如 `setup-d-drive.ps1` |
| 文档 | `README.md`、`Agent_all.md`、`AGENTS.md`、`agents2.md`～`agents7.md`、各阶段手册 | |
| 环境模板 | **`.env.example`** | 仅占位符，可公开 |
| 部署 | `docker-compose.yml`、`.gitignore` | |
| 本清单 | `GITHUB_UPLOAD_CHECKLIST.md` | |

---

## 二、禁止提交（已被 .gitignore 忽略）

| 项 | 原因 |
|----|------|
| `.env` | 含真实 API Key、数据库密码、JWT、邮件/微信密钥 |
| `frontend/node_modules/` | 体积大，`npm install` 可恢复 |
| `backend/target/` | Maven 编译产物 |
| `frontend/dist/` | 前端构建产物 |
| `ai-service/.venv/`、`__pycache__/`、`.pytest_cache/` | Python 环境与缓存 |
| `*.pem`、`certs/` | 微信支付私钥 |
| `D:/ecommerce-agent-data/`（项目外） | 用户上传文件、PG 数据、Redis 持久化 |
| `.idea/`、`.vscode/`、`.claude/` | 本地 IDE / Cursor 配置 |
| `*.log` | 运行日志 |

---

## 三、上传前自检命令

在项目根目录执行：

```powershell
cd "D:\比赛\项目\项目二\E-Commerce AI Operations Agent"

git init
git add .
git status
```

**确认 `git status` 中不出现：**

- [ ] `.env`
- [ ] `node_modules`
- [ ] `target`
- [ ] `__pycache__` / `.pytest_cache`
- [ ] 任何 `*.pem`

**确认会出现：**

- [ ] `.env.example`
- [ ] `README.md`
- [ ] `backend/src/`、`frontend/src/`、`ai-service/`

---

## 四、推送到 GitHub

```powershell
git commit -m "Initial commit: E-Commerce AI Operations Agent"
git branch -M main
git remote add origin https://github.com/<用户名>/<仓库名>.git
git push -u origin main
```

---

## 五、他人 clone 后验证

- [ ] `copy .env.example .env` 并填写 `DEEPSEEK_API_KEY`
- [ ] `docker compose up -d` 或本机已有 PG/Redis
- [ ] 按 `README.md` 启动 ai-service → backend → frontend
- [ ] `http://localhost:8000/health` 正常
- [ ] 能注册登录并上传 `sample-data/orders_sample.csv`

---

*与 `Agent_all.md` §16 安全提醒一致。*
