# AI 电商运营分析 Agent
第一阶段：MVP 开发
Phase 1 · MVP Development (Day 1–7)

## 第 一 阶段 · 开发操作手册

**阶段目标**
7 天内完成可演示的最小可用产品（MVP）：用户上传 CSV → AI 自动分析 → 图表展示 → 输出运营报告。

**使用工具总览：**
* Cursor — 前后端代码生成与调试
* Claude — 架构设计、Prompt 工程、Agent 逻辑
* DeepSeek API — AI 分析能力接入

### Step 1 · 项目初始化与架构搭建
工具：Cursor + Claude

**第一步：询问 Claude 生成项目结构**
📌 发给 Claude 的 Prompt
> 我要做一个 AI 电商运营分析平台，技术栈如下：
> - 前端：Vue3 + Element Plus + ECharts
> - 后端：Spring Boot + JWT + MyBatis Plus
> - AI 服务：Python FastAPI + LangGraph
> - 数据库：PostgreSQL + Redis
> 
> 请帮我生成完整的项目目录结构，前后端分离，
> 并说明每个目录的用途。

**第二步：用 Cursor 初始化项目**
📌 在 Cursor 中输入
> 按照以下目录结构初始化一个 Spring Boot 3 项目，
> 使用 Maven，包名 com.ecommerce.agent，
> 添加依赖：spring-boot-starter-web, 
> spring-boot-starter-data-jpa, 
> mybatis-plus-boot-starter, 
> jjwt, postgresql, redis。
> 生成 pom.xml 和基础启动类。

### Step 2 · 用户登录模块（JWT）
工具：Cursor

**第一步：生成登录接口**
📌 在 Cursor 中输入
> 在 Spring Boot 项目中实现 JWT 登录功能：
> 1. 创建 User 实体类（id, username, password, email, createdAt）
> 2. 创建 UserController，包含 /api/auth/login 和 /api/auth/register 接口
> 3. 使用 BCrypt 加密密码
> 4. 登录成功后返回 JWT token（有效期 7 天）
> 5. 创建 JwtInterceptor 拦截器，验证接口权限
> 请生成完整代码。

**第二步：生成前端登录页**
📌 在 Cursor 中输入
> 用 Vue3 + Element Plus 生成登录页面：
> - 包含用户名、密码输入框和登录按钮
> - 登录成功后将 JWT token 存入 localStorage
> - 跳转到首页 /dashboard
> - 加入表单验证（不能为空）
> - 样式简洁，居中布局。

### Step 3 · CSV / Excel 文件上传
工具：Cursor

📌 在 Cursor 中输入
> 在 Spring Boot 中实现文件上传接口：
> - POST /api/file/upload
> - 支持 .csv 和 .xlsx 文件
> - 文件保存到 /uploads 目录，记录文件名、上传时间、用户ID到数据库
> - 返回 fileId 供后续分析使用
> - 文件大小限制 20MB
> 请生成 Controller、Service、Entity 完整代码。

📌 前端上传组件（Cursor）
> 用 Vue3 + Element Plus 的 el-upload 组件实现文件上传页面：
> - 支持拖拽上传
> - 只允许 .csv 和 .xlsx 格式
> - 上传成功后显示文件名和上传时间
> - 上传后自动跳转到分析页面，携带 fileId。

### Step 4 · AI 自动分析（接入 DeepSeek）
工具：Cursor + Claude + DeepSeek API

**第一步：询问 Claude 设计分析 Prompt**
📌 发给 Claude 的 Prompt
> 我有一份电商订单 CSV 数据，字段包括：
> 订单号、商品名、销量、金额、下单时间、用户ID、转化率。
> 
> 请帮我设计一个 System Prompt，让 DeepSeek 扮演
> "电商运营分析师"角色，分析以下维度：
> 1. 销量趋势（上升/下降/平稳）
> 2. 转化率是否异常
> 3. 客单价变化
> 4. 给出 3 条具体运营建议
> 
> 输出格式要求：JSON，包含 summary、metrics、suggestions 字段。

**第二步：用 Cursor 实现分析接口**
📌 在 Cursor 中输入
> 用 Python FastAPI 实现一个 AI 分析接口：
> - POST /analyze
> - 接收 fileId，读取对应 CSV 文件
> - 用 Pandas 提取关键指标（总销量、GMV、转化率、客单价）
> - 调用 DeepSeek API（model: deepseek-chat），传入指标数据和 System Prompt
> - 返回 JSON：{ summary, metrics, suggestions }
> - DeepSeek API Key 从环境变量读取
> 请生成完整 FastAPI 代码。

### Step 5 · 图表生成
工具：Cursor

📌 在 Cursor 中输入
> 用 Vue3 + ECharts 实现数据分析结果展示页面：
> - 展示折线图：近 30 天销量趋势
> - 展示柱状图：各商品 GMV 对比
> - 数据来源：调用后端 /api/analysis/result?fileId=xxx 获取
> - 图表支持 tooltip 和 legend
> - 页面顶部显示 AI 分析摘要文字（summary 字段）。

### Step 6 · AI 运营报告生成
工具：Cursor + Claude

**第一步：询问 Claude 设计报告结构**
📌 发给 Claude 的 Prompt
> 请帮我设计一份"电商 AI 运营日报"的 Prompt 模板，
> 输入数据：今日销量、GMV、转化率、客单价、异常商品列表。
> 输出要求：
> - 今日运营概况（2-3句话）
> - 发现的异常或问题（列表）
> - 针对性的运营建议（3条）
> - 明日重点关注事项（2条）
> 用 Markdown 格式输出，适合直接展示给商家。

**第二步：用 Cursor 实现报告接口**
📌 在 Cursor 中输入
> 在 FastAPI 中新增报告生成接口：
> - POST /report/generate
> - 接收 fileId 和日期范围
> - 调用 DeepSeek API 生成 Markdown 格式运营报告
> - 将报告保存到数据库，返回 reportId
> - 另增 GET /report/{reportId} 接口读取报告内容。

### 阶段完成检验
完成本阶段后，应能做到以下演示：
* 打开网页，完成注册/登录
* 上传一份淘宝订单 CSV 文件
* 页面自动展示销量折线图和商品 GMV 柱状图
* 页面展示 AI 生成的分析摘要和运营建议
* 点击「生成报告」输出一份 Markdown 格式的运营日报
* ✅ 满足以上 5 点即可进入第二阶段。