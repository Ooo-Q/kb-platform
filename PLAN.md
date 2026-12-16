# PLAN.md — 开发计划与进度看板

> 每完成一个阶段，AI 负责勾选并填完成日期。用户看这里就知道"下一步开发什么、做到哪了"。

## 阶段 0：工程地基 ✅ 2026-12-06
- [x] 后端 Spring Boot 3.5 脚手架 + 统一响应/异常/参数校验 + Knife4j（2026-12-06）
- [x] 前端 Vite + Vue3 + TS + Naive UI + Pinia + Router + axios（2026-12-06）
- [x] docker-compose.yml（Redis/RabbitMQ/Milvus/MinIO）（2026-12-06，compose 文件已校验；起容器由用户执行）
- [x] Flyway 集成（2026-12-06，启动自动建 flyway_schema_history；V1 建表脚本按 SPEC 随阶段 1 加入）
- [x] Git 初始化 + .gitignore + 关联 GitHub（2026-12-06，已推送 https://github.com/Ooo-Q/kb-platform）
- 验收：/health 返回 {code:0,message,data} ✓；docker 一键起依赖（已在本机验证，容器由用户启动）

## 阶段 1：认证授权 ✅ 2026-12-06
- [x] Flyway 建表：用户/角色/用户-角色关联（V1__init.sql，含 ADMIN/USER 角色与 admin/admin123 账号）（2026-12-06）
- [x] Spring Security 6 + JWT（单 token，24 小时有效，无 refresh token、无黑名单）（2026-12-06）
- [x] 注册/登录/登出/当前用户接口（2026-12-06）
- [x] RBAC 接口权限（用户-角色；/api/admin/** 仅 ADMIN，其余登录即可）（2026-12-06）
- 验收：注册→登录→登出全通；USER 访问 /api/admin/** 得 403、ADMIN 放行；禁用账号的登录与已签发 token 均被拒；无 token 访问受保护接口得 401（2026-12-06 实测通过）

## 阶段 2：管理后台 ✅ 2026-12-07
- [x] admin 端布局 + 登录页（/admin/login、侧边栏导航、当前用户与退出登录、路由守卫仅 ADMIN）（2026-12-07）
- [x] 用户 CRUD（分页 + 关键词搜索 + 新增 + 编辑 + 删除 + 禁用/启用）（2026-12-07）
- [x] 角色 CRUD + 分配角色（编码自动大写；内置角色/在用角色保护；不能操作自己）（2026-12-07）
- 验收：后台能增删改查用户、角色、分配角色（2026-12-07 实测：26 项接口用例全部通过；前端 vue-tsc + vite build 通过；/admin/login 可访问、/api 代理正常）

## 阶段 3：业务核心（纯 CRUD 知识库）✅ 2026-12-07
- [x] Flyway 建表：知识库/分类/标签/文档（V2__business.sql，5 张表）（2026-12-07）
- [x] 文档上传（存对象存储）/列表/详情/编辑/移动分类/删除（2026-12-07）
- [x] 用户端浏览 + 关键词搜索（MySQL LIKE：标题 + 解析文本）（2026-12-07）
- 验收：纯 CRUD 知识库系统完整可用（2026-12-07 实测：29 项接口用例全部通过，含真实上传 PDF 到对象存储、预签名下载链接、私有库权限、级联删除；前端 vue-tsc + vite build 通过）

## 阶段 4：文档向量化（AI 数据准备）✅ 2026-12-07
- [x] Tika 解析 PDF/Word/MD（tika-core + tika-parsers-standard-package 3.4.0）（2026-12-07）
- [x] 切片 + Embedding（500 字 / 重叠 50 字；硅基流动 BGE-M3，1024 维，批量 16）（2026-12-07）
- [x] 写入 Milvus（collection kb_chunks，COSINE，RESTful API；向量主键 = kb_chunk.id）（2026-12-07）
- [x] RabbitMQ 异步处理 + 文档状态流转（队列 doc.process，JSON {docId}，状态 0→1/2）（2026-12-07）
- 验收：上传后异步完成解析+向量化，状态"处理中→已完成"（2026-12-07 实测：Markdown 686 字 → 2 切片 → Milvus 2 条向量；PDF 解析成功；空文本文档正确置为失败；删除文档后向量被清理）

## 阶段 5：RAG 问答引擎 ✅ 2026-12-07
- [x] 检索 top-k（问句向量化 → Milvus COSINE 检索 top-5，支持按知识库过滤）（2026-12-07）
- [x] Prompt 拼接 + DeepSeek 流式（LangChain4j 1.24.1 调用 deepseek-chat）（2026-12-07）
- [x] SSE 流式返回 + 引用出处（type=token → type=refs → type=done）（2026-12-07）
- [x] 问答记录入库（kb_qa_record：问题/答案/引用 JSON/时间）（2026-12-07）
- 验收：提问后 AI 带引用出处、流式回答（2026-12-07 实测：25 个 token 事件流式返回；答案"保修期三年"来自资料；引用 1 条含 docId/标题/摘要；记录已入库且 refs 完整）

## 阶段 6：Agent 工具调用 ✅ 2026-12-07
- [x] Function Calling 定义工具（LangChain4j @Tool + AiServices，最多 3 轮工具调用）（2026-12-07）
- [x] "总结分类 / 对比文档 / 列最近更新"（summarizeCategory / compareDocs / listRecentDocs，按当前用户可见性过滤）（2026-12-07）
- 验收：AI 能调后端接口完成任务（2026-12-07 实测：三个问题分别触发 listRecentDocs / summarizeCategory / compareDocs，SSE 推送 tool 事件并给出正确回答）

## 工程优化记录（非阶段，2026-12-07）
- [x] 用户端注册页 `/register`
- [x] 后台「知识库管理」`/admin/kbs`、「文档管理」`/admin/docs`
- [x] 数据概览真实统计（`GET /api/admin/stats`）
- [x] 删除用户时释放用户名，支持同名重新注册
- [x] Redis 接入限流：问答/Agent 每用户 20 次/分钟
- [x] 单元测试 8 个（TextChunker 4、JwtTokenProvider 4），`mvn package` 自动执行
- 不做：单 JWT 黑名单（规范禁止）、扫描版 PDF OCR（超出范围）

## 阶段 6.5：MCP Server（知识库对外接入）✅ 2026-12-07
- [x] 后端暴露纯检索接口 `POST /api/qa/search`（复用 embedding + Milvus，不经过 LLM）（2026-12-07）
- [x] 新增 `mcp-server/`（Node + 官方 MCP SDK，stdio 传输），三个工具：`list_knowledge_bases` / `search_knowledge_base` / `ask_knowledge_base`（2026-12-07）
- [x] 鉴权复用后端 JWT：MCP Server 用账号登录拿 token，可见性规则与网页完全一致（2026-12-07）
- 验收：MCP 客户端调用三个工具全部成功 —— 列出 3 个知识库、检索命中 3 条片段（含标题/docId/相似度）、RAG 问答返回答案 + 引用出处（2026-12-07）
- 说明：**不改动任何已有检索/问答逻辑**，只是在外面加一层协议适配；Cursor / Claude Desktop 通过 stdio 启动 `mcp-server/src/index.js` 即可调用

## 阶段外优化（2026-12-14）
- [x] 角色固定 ADMIN/USER，移除角色管理页与写接口（2026-12-14）
- [x] 用户中心 /profile：资料、改密码、我的知识库/文档（2026-12-14）
- [x] 上传文档支持自定义标题；管理端列表整行点击进详情，文档管理新增编辑弹窗（2026-12-14）
- [x] 智能助手对话记录落库（V5 kb_agent_record），AI 问答/智能助手历史逐条删除（2026-12-14）
- [x] 全站界面重构：统一白色浅色风格、纵向撑满、分页居中贴底、滚动条、返回逻辑（2026-12-14）
- [x] 界面细节：前端 logo 改简约黑白（BrandMark + favicon）、知识库详情表格留白统一（2026-12-16）
- [x] 用户端知识库详情补充“编辑知识库”（名称 / 描述 / 公开私有）（2026-12-16）
- [x] 用户中心优化：我的知识库/文档显示全部并可逐条编辑删除；文档隐藏处理状态、知识库名可跳转；卡片内边距统一（2026-12-16）

## 阶段 7：部署上线
- [ ] 前后端 Dockerfile + Nginx
- [ ] 完整 docker-compose
- [ ] GitHub Actions CI/CD
- [ ] 云服务器上线
- 验收：一条命令上线，公网可访问
