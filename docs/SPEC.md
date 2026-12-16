# SPEC.md — kb-platform 需求与技术规格（详细）

> 本文件是项目的**详细规格**。AI 开发每个阶段前必须先读本文件，按这里的字段、接口、流程实现，不得自行发挥或简化。

## 一、功能需求

### 1. 认证授权（阶段1）
- 注册：用户名 + 密码 + 昵称；密码 BCrypt 加密；用户名唯一
- 登录：用户名 + 密码 → 返回 JWT（单 token，无刷新）
- 登出：前端清除 token（无服务端黑名单）
- RBAC：用户-角色两级；角色固定两种：ADMIN（管理员）、USER（普通用户）
- 权限：/api/admin/** 仅 ADMIN 可访问；用户端接口登录即可
- 首次启动自动初始化一个 ADMIN 账号（admin / admin123，可改）

### 2. 管理后台（阶段2，仅 ADMIN）
- 用户管理：分页列表、新增、编辑、删除、禁用/启用、分配角色
- 角色：固定 ADMIN / USER 两种（Flyway 初始化），不提供角色增删改，仅提供列表用于分配
- 知识库管理：列表、新增、编辑、删除
- 文档管理：列表、查看处理状态、删除

### 3. 业务核心（阶段3）
- 知识库：创建（名称/描述/公开私有）、列表、编辑、删除
- 分类：知识库下的树形分类（parent_id 递归）
- 标签：文档标签（多对多）
- 文档：上传（PDF/Word/Markdown）、列表、详情、编辑标题、移动分类、删除
- 搜索：标题/内容关键词（MySQL LIKE，不做语义搜索）

### 4. 文档向量化（阶段4）
- 上传后异步：Tika 解析 → 切片 → BGE-M3 向量化 → 写 Milvus
- 文档状态机：0=处理中 → 1=已完成 / 2=失败
- RabbitMQ：上传后发消息，消费者异步处理，更新状态

### 5. RAG 问答（阶段5）
- 提问 → 向量检索 top5 → 拼 Prompt → DeepSeek 流式回答 → 引用出处
- SSE 流式返回
- 问答记录入库（问题/答案/引用/时间）

### 6. Agent 工具（阶段6）
- Function Calling 三个工具：总结某分类下所有文档、对比两篇文档、列出最近更新文档
- AI 判断何时调工具 → 调后端接口 → 结果回填 → 生成回答

### 6.5 MCP Server（阶段6.5）
- 把「向量检索 + RAG 问答」封装成 MCP Server，供 Cursor / Claude Desktop 等外部 AI 客户端通过 MCP 协议调用
- 三个工具：list_knowledge_bases（列知识库）、search_knowledge_base（语义检索）、ask_knowledge_base（RAG 问答 + 引用）
- 后端提供纯检索接口 POST /api/qa/search（复用 embedding + Milvus，不做 LLM 生成）
- 鉴权沿用 JWT：MCP Server 用账号登录后端拿 token，可见性规则与网页完全一致
- 不改变已有 RAG / Agent 逻辑，只在外面加一层协议入口

## 二、数据模型（Flyway 建表）

### kb_user 用户
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键自增 |
| username | VARCHAR(50) | 唯一 |
| password | VARCHAR(100) | BCrypt |
| nickname | VARCHAR(50) | 昵称 |
| email | VARCHAR(100) | 可空 |
| status | TINYINT | 0禁用 1正常 |
| create_time | DATETIME | |
| update_time | DATETIME | |
| deleted | TINYINT | 0未删 1已删 |

### kb_role 角色
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| role_code | VARCHAR(50) | ADMIN / USER |
| role_name | VARCHAR(50) | 管理员 / 普通用户 |
| create_time | DATETIME | |
| deleted | TINYINT | |

### kb_user_role 用户-角色关联
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| user_id | BIGINT | |
| role_id | BIGINT | |

### kb_knowledge_base 知识库
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| name | VARCHAR(100) | |
| description | VARCHAR(500) | 可空 |
| owner_id | BIGINT | 归属用户 |
| is_public | TINYINT | 0私有 1公开 |
| create_time | DATETIME | |
| update_time | DATETIME | |
| deleted | TINYINT | |

### kb_category 分类
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| kb_id | BIGINT | 所属知识库 |
| name | VARCHAR(100) | |
| parent_id | BIGINT | 0=顶级 |
| sort | INT | 排序 |
| create_time | DATETIME | |
| deleted | TINYINT | |

### kb_tag 标签
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| name | VARCHAR(50) | 唯一 |
| create_time | DATETIME | |
| deleted | TINYINT | |

### kb_doc_tag 文档-标签
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| doc_id | BIGINT | |
| tag_id | BIGINT | |

### kb_document 文档
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| kb_id | BIGINT | 所属知识库 |
| category_id | BIGINT | 分类，可空 |
| title | VARCHAR(200) | |
| file_name | VARCHAR(200) | 原始文件名 |
| file_path | VARCHAR(500) | MinIO 路径 |
| file_size | BIGINT | 字节 |
| file_type | VARCHAR(20) | pdf/docx/md |
| status | TINYINT | 0处理中 1已完成 2失败 |
| chunk_count | INT | 切片数 |
| content | LONGTEXT | Tika 解析后的纯文本（预览与工具使用） |
| create_by | BIGINT | 上传人 |
| create_time | DATETIME | |
| update_time | DATETIME | |
| deleted | TINYINT | |

### kb_chunk 文档切片
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| doc_id | BIGINT | |
| chunk_index | INT | 切片序号 |
| content | TEXT | 切片文本 |
| vector_id | VARCHAR(100) | Milvus 向量 ID |
| create_time | DATETIME | |

### kb_qa_record 问答记录
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| user_id | BIGINT | |
| kb_id | BIGINT | 可空（全局问答） |
| question | TEXT | |
| answer | TEXT | |
| refs | TEXT | 引用出处 JSON |
| create_time | DATETIME | |

### kb_agent_record 智能助手记录（V5）
| 字段 | 类型 | 说明 |
|---|---|---|
| id | BIGINT | 主键 |
| user_id | BIGINT | 提问用户 |
| question | TEXT | 问题 |
| answer | TEXT | 回答 |
| tools | TEXT | 工具调用 JSON（name + result） |
| create_time | DATETIME | |

## 三、API 清单（统一前缀 /api，响应 Result{code,message,data}）

### 认证
- POST /api/auth/register  注册
- POST /api/auth/login  登录→返回 token
- POST /api/auth/logout  登出
- GET  /api/auth/me  当前用户信息（含邮箱、角色）
- PUT  /api/auth/me  修改用户名/昵称/邮箱（用户名唯一，3-20 位）
- PUT  /api/auth/password  修改密码（校验原密码）

### 用户管理（ADMIN）
- GET    /api/admin/users  分页列表（支持关键词）
- POST   /api/admin/users  新增
- PUT    /api/admin/users/{id}  编辑
- DELETE /api/admin/users/{id}  删除
- PUT    /api/admin/users/{id}/status  禁用/启用
- PUT    /api/admin/users/{id}/roles  分配角色

### 角色（ADMIN）
- GET    /api/admin/roles  列表（固定 ADMIN / USER，只读，用于分配角色）

### 知识库
- GET    /api/kb  列表
- POST   /api/kb  创建
- PUT    /api/kb/{id}  编辑
- DELETE /api/kb/{id}  删除
- GET    /api/kb/{id}  详情

### 分类
- GET    /api/category?kbId=  树形列表
- POST   /api/category  新增
- PUT    /api/category/{id}  编辑
- DELETE /api/category/{id}  删除

### 标签
- GET    /api/tag  列表
- POST   /api/tag  新增
- DELETE /api/tag/{id}  删除

### 文档
- POST   /api/doc/upload  上传（multipart：file、kbId、categoryId?、tags?、title?）
- GET    /api/doc?kbId=&categoryId=&status=&keyword=&mine=  分页列表
- GET    /api/doc/{id}  详情
- PUT    /api/doc/{id}  编辑（标题/分类/标签）
- DELETE /api/doc/{id}  删除（级联删切片+向量）
- GET    /api/doc/search?keyword=  关键词搜索

### AI 问答
- POST /api/qa/ask  {question, kbId?}  → SSE 流式返回，末尾带引用出处
- POST /api/qa/search  {query, kbId?, topK?}  → 纯向量检索，返回片段（MCP / 外部集成用，不做 LLM）
- GET  /api/qa/records  问答历史（仅本人）
- DELETE /api/qa/records/{id}  删除自己的问答记录

### Agent
- POST /api/agent/chat  {message}  → SSE 流式，AI 可调工具
- GET  /api/agent/records  对话历史（仅本人，分页）
- DELETE /api/agent/records/{id}  删除自己的记录

## 四、RAG 技术细节（阶段4-5）

- 解析：Apache Tika（PDF/Word/Markdown）
- 切片：chunk size 500 字，overlap 50 字
- Embedding：BGE-M3（硅基流动 SILICONFLOW_API_KEY）
- 向量库：Milvus，collection 名 kb_chunks，维度 1024
- 检索：top-k = 5，按相似度降序
- Prompt 模板：系统提示（"你是知识库助手，只根据给定上下文回答，不知道就说不知道"）+ 检索到的 5 个片段 + 用户问题
- 回答模型：DeepSeek（deepseek-chat，DEEPSEEK_API_KEY）
- 引用出处：返回每个引用片段的 doc_id、文档 title、片段内容摘要
- 流式：Spring SseEmitter，逐段推送
- SSE 事件格式：先逐段推送答案文本（type=token），全部推完后发一条 type=refs 事件携带引用出处 [{docId, title, snippet}]
- 文档处理状态感知：上传后状态为处理中，前端每 2 秒轮询 GET /api/doc/{id}，直到状态变为已完成或失败

## 五、前端页面清单（Vue3 + Naive UI + TS）

### admin 端（路由 /admin，仅 ADMIN）
- /admin/login  登录页
- /admin/dashboard  仪表盘（文档数/用户数/问答数三个统计卡片）
- /admin/users  用户管理（表格+增删改+分配角色）

- /admin/kbs  知识库管理（整行点击进入详情）
- /admin/docs  文档管理（整行点击进详情，支持编辑/删除）

### user 端（路由 /，登录用户）
- /  首页（知识库列表）
- /kb/:id  知识库详情（编辑/删除知识库 + 文档列表 + 分类下拉筛选 + 分类/文档管理 + 上传文档）
- /doc/:id  文档详情（内容预览）
- /qa  AI 问答（流式对话、引用可点、历史记录可删）
- /agent  智能助手（工具调用、历史记录可删）
- /profile  用户中心（账号信息、修改密码、我的知识库/文档，均可编辑删除；文档可跳转所属知识库）

### 前端工程约定
- axios 统一实例，baseURL=/api，拦截器加 token、统一错误提示
- Vite proxy：/api → http://localhost:8080
- Pinia 存 token 和用户信息

## 六、关键设计决策

- 安全：单 JWT，无刷新无黑名单；Security 6 lambda DSL；RBAC 用户-角色两级
- 跨域：Vite proxy（开发）+ Nginx 反代（生产），后端不配 CORS
- 数据库：开发期 MySQL 用本机（Flyway 自动建表 V1__init.sql）；部署期（阶段7）docker-compose 需补上 MySQL 容器，或改用云数据库
- 异步：RabbitMQ，队列名 doc.process，上传后发消息
- 文件存储：MinIO（S3 协议），bucket 名 kb-docs，端口 9100/9101
  - 2026-12-06 备注：官方 `minio/minio` 镜像已从 Docker Hub 下架，docker-compose 改用协议兼容的社区 fork 镜像 `pgsty/silo`，
    端口与 S3 API 不变，后端继续用 MinIO SDK 即可
- 中间件端口：Redis 6379 / RabbitMQ 5672·15672 / Milvus 19530 / MinIO 9100·9101
- 建库命令（用户手动）：CREATE DATABASE kb_platform DEFAULT CHARACTER SET utf8mb4;

## 七、开发注意事项（易踩坑，AI 必须遵守）

- 上传大小限制：application.yml 设 spring.servlet.multipart.max-file-size=50MB 和 max-request-size=50MB（默认 1MB，传 PDF 会报错）
- Tika 依赖：解析 PDF/Word 必须加 tika-parsers-standard-package，否则解析不出内容
- JWT 有效期：24 小时（登录后签发）
- Flyway 初始化数据：V1__init.sql 里除了建表，还要 INSERT 两个角色（ADMIN/USER）和一个 admin 用户（密码 BCrypt）
- MyBatis-Plus：配置分页插件 PaginationInnerInterceptor，否则分页失效
- SSE：用 Spring SseEmitter，并确保响应不缓冲（produces=text/event-stream）
- 编码：MySQL 表 utf8mb4；Java 文件 UTF-8；前端请求统一 JSON
- Boot 3 陷阱：用 jakarta.*（禁止 javax.*）；Security 6 用 lambda DSL

## 八、补充约定（消除歧义，AI 按此实现）

- 分页：列表接口统一 pageNum（默认1）+ pageSize（默认10）参数，返回 { total, list }
- 统一响应 code：0=成功，400=参数错，401=未认证，403=无权限，500=服务错（HTTP 状态码同步对应）
- 登录返回：{ token, user: { id, username, nickname, roles } }
- 注册校验：用户名 3-20 位，密码至少 6 位
- 上传参数：POST /api/doc/upload 除文件外，表单带 kbId（必填）、categoryId（可空）、tags（可空，逗号分隔）、title（可空，留空取文件名）
- 知识库权限：is_public=1 所有人可见；is_public=0 仅 owner 和 ADMIN 可见/可操作
- 删除级联：删知识库→级联删其分类、文档（含切片+向量）、标签关联；删文档→级联删切片+Milvus 向量
- Milvus collection：首次写入前自动创建（kb_chunks，维度1024，metric=COSINE）
- RabbitMQ 消息体：JSON {"docId": 123}，消费者据此查询文档并处理
- 文档详情页：展示解析后的纯文本预览 + 元数据（标题/大小/类型/状态/上传时间）+ 下载原文件按钮
- Agent 三个工具（Function Calling）：
  1. summarizeCategory(categoryId)：返回该分类下所有文档的内容汇总
  2. compareDocs(docId1, docId2)：返回两篇文档的对比
  3. listRecentDocs(limit=10)：返回最近更新的文档列表
- token 存 localStorage + Pinia，登录写入，登出清除
