# 项目介绍 — kb-platform 企业知识库平台

## 一句话

一个前后端分离的企业知识库系统：上传文档 → 自动解析切片 → 向量化入库 → 自然语言问答（带引用出处）→ 还能让 AI 自己调接口查数据。

## 它能做什么

| 能力 | 说明 |
|---|---|
| 文档管理 | 上传 PDF / Word / Markdown（≤50MB），分类、标签、搜索、下载原文件 |
| 自动向量化 | 上传后异步解析（Tika）→ 按 500 字/重叠 50 字切片 → BGE-M3 转 1024 维向量 → 写 Milvus |
| RAG 问答 | 提问 → 向量检索 top-5 → 拼 Prompt → DeepSeek 流式回答，**带引用出处**（哪篇文档、哪段原文） |
| Agent 助手 | AI 自己判断要不要调工具：汇总某个分类、对比两篇文档、列出最近更新 |
| MCP 接入 | 把知识库检索与问答封装成 MCP 工具，Cursor / Claude Desktop 可直接调用 |
| 权限体系 | 单 JWT 登录 + 两级 RBAC（ADMIN / USER）；知识库分公开/私有；后台仅管理员可进 |
| 管理后台 | 用户管理（增删改、禁用、分配角色）、知识库管理、文档管理（编辑/删除）、数据概览 |
| 用户中心 | 头像菜单 → 个人中心：改用户名/昵称/邮箱、改密码；我的知识库、我上传的文档可编辑/删除，文档可跳转所属知识库 |

## 技术架构

    浏览器（Vue3 + Naive UI + Pinia）
       │  axios（统一拦截器，/api 前缀）
       ▼
    Nginx / Vite 代理
       ▼
    Spring Boot 3.5（Java 21）
       ├── Spring Security 6 + JWT（无状态）
       ├── MyBatis-Plus ──── MySQL 8（业务数据）
       ├── Flyway ────────── 数据库版本管理（V1~V5）
       ├── MinIO SDK ─────── 对象存储（原文件）
       ├── RabbitMQ ──────── doc.process 异步队列
       ├── Apache Tika ───── 文档解析
       ├── BGE-M3 API ────── 向量化（硅基流动）
       ├── Milvus ────────── 向量检索（kb_chunks，COSINE）
       └── LangChain4j ───── DeepSeek 流式对话 + Function Calling
    MCP Server（mcp-server/，Node + 官方 SDK）
       └── stdio JSON-RPC ── 调用后端 /api/qa/search 与 /api/qa/ask

## 三条核心链路

### 1. 文档入库（异步）

    上传 → 存对象存储 → 写 kb_document(status=0) → 事务提交后发 MQ
         → 消费者：Tika 解析 → 切片 → 批量向量化 → 写 kb_chunk + Milvus
         → 等向量可检索 → status=1（失败则 2）

### 2. RAG 问答（流式）

    问题 → 向量化 → Milvus top-5 → 拼 Prompt（系统提示 + 资料 + 问题）
         → DeepSeek 流式 → SSE 逐段推 token → 最后推 refs（docId/标题/摘要）→ 落库

### 3. Agent 工具调用

    用户提问 → 模型判断需要数据 → 返回 tool_calls
             → 后端执行 @Tool 方法（查 MySQL）→ 结果回填
             → 模型基于真实数据回答（SSE 同时推送"调用了哪个工具"）

### 4. MCP 外部调用

    外部 AI（Cursor / Claude Desktop）
         → stdio JSON-RPC（initialize / tools/list / tools/call）
         → mcp-server 登录后端拿 JWT
         → POST /api/qa/search（检索片段）或 /api/qa/ask（RAG 问答）
         → 结果转成 MCP content 返回给客户端

## 技术选型理由（面试问答）

| 选择 | 为什么 |
|---|---|
| Spring Boot 3.5 + Java 21 | 当前主流 LTS；Boot 3 全面 jakarta，Security 6 用 lambda DSL |
| 单 JWT（无 refresh / 黑名单） | 无状态、可水平扩展；代价是登出后旧 token 在有效期内仍可用 |
| MyBatis-Plus | 单表 CRUD 免写 SQL，分页插件开箱即用；复杂查询可写注解 SQL |
| Flyway | 表结构进 Git、可审查、多环境一致；禁止手工改表 |
| 对象存储（S3） | 文件不进数据库；预签名 URL 让浏览器直连存储，后端不转发大文件 |
| RabbitMQ | 解析/向量化耗时长，异步化让上传接口毫秒级返回；失败不重试避免堵队列 |
| Milvus | 向量检索专用，支持 COSINE 与亿级近邻搜索 |
| LangChain4j 1.x | 统一封装 OpenAI 兼容协议，@Tool 注解直接实现 Function Calling |
| SSE 而非 WebSocket | 单向流式，走普通 HTTP，断线重连简单；配合 fetch 可带 JWT 头 |
| Naive UI | Vue3 + TS 类型完整，无全局样式污染，组件够用 |
| MCP Server（Node + 官方 SDK） | 协议适配层，不改后端任何检索/问答逻辑；stdio 适合本地 IDE 与桌面客户端 |

## 工程亮点

- **统一响应 / 统一异常 / 参数校验**：所有接口 {code,message,data}，HTTP 状态码同步
- **权限双层**：前端路由守卫负责体验，后端 hasRole("ADMIN") 负责安全
- **自动化验收**：每个阶段用真实 HTTP 用例验证（累计 100+ 条断言），不靠"看着像能用"
- **可移植**：仓库里没有绝对路径，.env 不入库，换电脑只要装好 JDK/Maven/MySQL/Docker

## 已知局限（后续可优化）

1. 单 JWT 无黑名单：改角色/删用户后，旧 token 到期前仍有效（规范要求，不做黑名单）
2. 扫描版 PDF 没有文本层，解析会失败（可接 OCR）
3. 分页上限 100 条、关键词搜索基于 LIKE，超大知识库需要 ES
4. 单元测试覆盖的是切片与 JWT 两个纯逻辑模块，接口层仍靠脚本验收

## 目录速览

    backend/   Spring Boot（controller/service/mapper/entity/dto/config/mq/agent/security）
    frontend/  Vue3（views 页面、api 封装、stores、router、layouts）
    docker/    中间件编排（Redis/RabbitMQ/Milvus/对象存储）
    mcp-server/ MCP Server（Node），把检索/问答暴露给外部 AI 客户端
    docs/      SPEC.md 规格、PROJECT_INTRO.md 介绍、CHECKLIST.md 验收清单
