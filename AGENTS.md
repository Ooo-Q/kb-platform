# AGENTS.md — kb-platform 项目 AI 协作规范（唯一权威）

> 本文件是给 AI 编码助手（Cursor/Claude/Codex）的**唯一权威规范**。
> 任何 AI 开始工作前必须先读本文件，并严格遵守。用户每次说"继续下一阶段"时按本文件第 6 节工作流自主执行。

## 1. 项目概述
企业知识库平台：用户上传文档，系统自动解析并向量化，支持自然语言问答（RAG）并带引用出处。前后端分离，含管理后台（admin）与用户端（user）。

## 2. 技术栈清单（锁死，禁止改动）
### 后端
- Java 21（LTS）
- Spring Boot 3.5.x（**禁止用 4.0**）
- Spring Security 6.5.x（随 Boot 管理，不手动指定）
- JWT：**单 token**（无 refresh token、无黑名单）
- MyBatis-Plus 3.5.18，用 mybatis-plus-spring-boot3-starter
- MySQL 8.0（**本机，不用 Docker**）
- Redis 7（Docker，端口 6379）
- RabbitMQ（Docker，端口 5672/15672）
- LangChain4j 1.x **稳定版**（不用 beta）
- Milvus（Docker standalone，端口 19530）
- Apache Tika（文档解析）
- MinIO（Docker，文档存储，端口 9100/9101）
- Flyway（数据库自动迁移）
- Knife4j（接口文档）

### 前端
- Vue3 + Vite + TypeScript
- Naive UI（**禁止用 Element Plus**）
- Pinia（状态管理）+ Vue Router + axios

### 工程化
- Docker Compose、Nginx、GitHub Actions
- 统一响应 Result / 统一异常 / 参数校验

### 扩展（阶段 6.5）
- MCP Server：Node.js + 官方 `@modelcontextprotocol/sdk`（stdio 传输，目录 `mcp-server/`）

## 3. 目录结构
- backend/ 后端（Spring Boot）
- frontend/ 前端（Vue3，一个项目，路由区分 /admin 与 /）
- docker/docker-compose.yml 中间件编排
- mcp-server/ MCP Server（Node，把知识库检索/问答暴露给 Cursor、Claude Desktop 等外部 AI）
- docs/ 文档

## 4. 环境与密钥规范（安全红线）
- 所有密钥放根目录 .env（**禁止提交 Git**）
- .env.example 提交（只有空 key 名，无真实值）
- 代码里禁止硬编码任何真实 key
- AI key 只放后端，前端零 key
- 对话模型：DeepSeek（deepseek-chat）
- 向量模型：硅基流动 BGE-M3
- 后端从环境变量读：${DEEPSEEK_API_KEY}、${SILICONFLOW_API_KEY}

## 5. Git 规范
- git 操作由**用户手动**执行，AI 不得执行任何 git 命令
- 提交信息格式：stage X: 阶段名
- .gitignore 排除：.env、target/、node_modules/、dist/、.idea/、*.iml

## 6. 开发工作流（AI 自动执行）
当用户说"继续下一阶段"时，按闭环自主执行，不要逐步等确认：
1. 读 AGENTS.md、docs/SPEC.md、PLAN.md，掌握技术栈、功能、数据表、API、RAG 参数、禁止事项、当前进度
2. 自主开发（严格按文档实现，不自行发挥；文档未写明的细节，用最主流、最合理的做法处理，并在汇报里说明做了什么假设）
3. 自主验收（对照 PLAN.md 验收标准逐条自查）
4. 更新 PLAN.md（勾选任务、填完成日期）与本文件第 14 节"当前进度"
5. 向用户汇报（中文大白话，分 5 块）：
   a. 本阶段做了什么（功能清单）
   b. 数据流/结构（数据从哪进→经过什么→到哪出）
   c. 核心技术原理（"是什么、为什么"，到面试能复述的程度）
   d. 改了哪些文件
   e. 下一阶段是什么
6. 【必做】汇报末尾单独加一行醒目提醒（固定话术）：「✅ 本阶段完成，请现在去 Cursor 源代码管理面板提交代码，提交信息：stage X: 阶段名」
注意：**不执行 git**。

## 7. 学习策略约定（AI 汇报必须遵守）
用户是"边做边学"：开发中学做法、整体流程、技术，项目完成后深入学原理。每次汇报用"数据流 + 大白话"讲清，不堆术语、不只丢代码。

## 8. 后端编码规范
- 分层：controller / service / mapper / entity / dto
- 统一响应 Result<T>：{ code, message, data }
- 统一异常 @RestControllerAdvice
- 参数校验 @Valid + 校验注解
- 命名：类大驼峰、方法/变量小驼峰、表/字段小写下划线
- 用 jakarta.*（Boot 3），**禁止 javax.***
- Security 6 用 lambda DSL 配置

## 9. 前端编码规范
- TS 严格模式
- 页面/组件大驼峰命名
- Pinia 管理状态
- 统一 axios 实例 + 拦截器（加 token、统一错误提示）
- 请求统一走 /api 前缀（开发由 Vite proxy 转发）

## 10. 数据库规范
- 表名小写下划线（kb_user、kb_role、kb_doc 等）
- 主键 id BIGINT 自增
- create_time / update_time（datetime），软删除 deleted（0/1）
- utf8mb4 编码
- 建表用 Flyway（backend/src/main/resources/db/migration/V1__xxx.sql）

## 11. API 规范
- RESTful
- 统一响应 Result<T>：{ code, message, data }，code=0 成功，非 0 失败
- HTTP 状态码同步：200 成功 / 400 参数错 / 401 未认证 / 403 无权限 / 500 服务错

## 12. AI 层规范
- RAG 流程：解析→切片→embedding(BGE-M3)→写 Milvus→检索 top-k→拼 Prompt→DeepSeek→引用出处
- 流式返回用 SSE（SseEmitter/Flux）
- key 从环境变量读

## 13. 禁止事项清单
- 禁止 Spring Boot 4.0（用 3.5.x）
- 禁止 Boot 2 / Security 5 旧写法（javax.*、非 lambda DSL）
- 禁止双 token / refresh token / 黑名单（只做单 JWT）
- 禁止用 Redis Stream 替代 RabbitMQ
- 禁止用 Element Plus（用 Naive UI）
- 禁止做：评论/点赞/收藏、多租户/协作、语义搜索、复杂图表、OAuth2
- 禁止硬编码 key
- 禁止后端配 CORS（用 Vite proxy + Nginx 反代）
- 禁止 AI 执行 git 命令
- 禁止跳过或打乱阶段顺序（按 PLAN.md 阶段 0→7 依次开发，先业务后 AI）

## 14. 当前进度
- 当前阶段：6.5 已完成（2026-12-07），准备进入阶段 7
- 已完成：阶段 0 工程地基；阶段 1 认证授权；阶段 2 管理后台；阶段 3 业务核心；阶段 4 文档向量化；阶段 5 RAG 问答；阶段 6 Agent 工具调用（LangChain4j @Tool + AiServices，三个工具 summarizeCategory/compareDocs/listRecentDocs，/api/agent/chat SSE 流式，前端 /agent 页）
- 阶段 6.5 已完成（2026-12-07）：MCP Server —— `mcp-server/` 把"向量检索 + RAG 问答"封装为 MCP 工具（list/search/ask），后端新增 `POST /api/qa/search`；Cursor / Claude Desktop 可通过 stdio 调用，可见性规则与网页一致
- 下一步：阶段 7 部署上线（前后端 Dockerfile + Nginx + 完整 docker-compose + GitHub Actions + 云服务器）
- 工程维护（2026-12-07）：清理了 IDEA 误导入的 Maven 项目；构建以命令行为准，Maven 与依赖仓库位置见 README「命令行启动与构建」
- 工程优化（2026-12-07，非阶段）：补用户端注册页、后台知识库/文档管理页、数据概览真实统计；删除用户时释放用户名（可同名重注册）；Redis 接入问答/Agent 限流（20 次/分钟）；新增 8 个单元测试（切片 4 + JWT 4）
- 功能与界面优化（2026-12-14，非阶段）：
  - 角色模型固定 ADMIN/USER：移除角色管理页与角色增删改接口，仅保留 GET /api/admin/roles 用于分配角色
  - 用户中心 /profile：改用户名/昵称/邮箱、改密码、我的知识库、我上传的文档（入口在头像菜单）
  - 上传文档支持自定义标题；管理端知识库/文档列表整行点击进详情，文档管理支持编辑
  - 智能助手对话记录落库（V5 kb_agent_record）：历史列表与逐条删除；AI 问答补齐逐条删除；两页进入自动恢复最近 20 条对话
  - 文档详情页头部显示文件信息（所属库/类型/大小/上传时间）、内容预览改用 n-scrollbar
  - 前端界面统一：白色浅色调、圆角卡片、纵向撑满布局、分页居中/贴底、滚动条统一、知识库详情重做（分类降级为下拉）
  - 文档详情/知识库详情返回按钮改为返回来源页（无历史时回退兜底路径）
- 界面细节（2026-12-16）：前端 logo 改用 BrandMark 组件（简约黑白书本标识，同步 favicon）；知识库详情表格留白与知识库管理页统一；删除未使用的 health.ts
- 功能补全（2026-12-16）：用户端知识库详情补充“编辑知识库”入口（名称 / 描述 / 公开私有），复用 `PUT /api/kb/{id}`
- 用户中心（2026-12-16）：我的知识库 / 我上传的文档由只显示 4 条改为显示全部（卡片内可滚动）
- 用户中心（2026-12-16）：我的知识库、我上传的文档每条记录增加“编辑 / 删除”操作（知识库改名称/描述/可见性，文档改标题/分类/标签）
- 用户中心（2026-12-16）：我上传的文档去掉处理状态显示，所属知识库名称可点击跳转到知识库详情

## 附录：操作分工约定（重要，AI 必守）

开发请在 Cursor 的 **Agent 模式**（不是普通 Chat）下进行，否则 AI 无法自动写文件、执行终端命令。

### AI 自动做（Agent 模式）
- 写所有代码、配置文件、SQL、Dockerfile
- 执行编译/构建类终端命令（如 mvn、npm install、npm run build 等）
- 更新 PLAN.md（勾选任务）和 AGENTS.md（当前进度）

### 用户手动做（AI 不执行，但必须在汇报里给出具体操作步骤）
- 起 Docker 容器（docker compose up -d、docker compose down 等）
- 填 .env 真 key（AI 绝不接触真 key）
- 本机 MySQL 建库（AI 给 create database 命令，用户用 Navicat 或终端执行）
- GitHub 建仓（需用户账号登录，AI 无法代做）
- git 提交推送（用户用 Cursor 图形界面，AI 不得执行 git）

### 汇报时的固定动作（重要）
每阶段汇报末尾，除了提醒提交代码，还必须：
1. 单独列出本阶段所有"用户手动做"的事项
2. 每一项都在聊天框里给出具体、可直接照做的操作步骤或命令（例如起 Docker 要写清"在哪个目录、执行哪条命令"），不要只说一句"你去做什么"
