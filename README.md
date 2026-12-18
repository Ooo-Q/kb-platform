# kb-platform 企业知识库平台

一个前后端分离的企业知识库系统：上传文档，系统自动解析并向量化，支持自然语言问答（RAG）并带引用出处。

## 功能
- 认证授权（Spring Security + JWT + RBAC，单 token）
- 管理后台：用户 / 知识库 / 文档管理
- 用户端：知识库浏览、关键词搜索、AI 问答、上传、用户中心（资料/密码/我的内容）
- AI：RAG 问答、Agent 工具调用
- MCP：把知识库检索/问答暴露给 DSH、Codex（`mcp-server/`）

## 技术栈
- **后端**：Java 21 / Spring Boot 3.5.16 / Spring Security 6 / MyBatis-Plus 3.5.18 / MySQL 8 / Redis 7 / RabbitMQ / LangChain4j / Milvus / Tika / MinIO / Flyway / Knife4j
- **前端**：Vue 3 / Vite / TypeScript / Naive UI / Pinia / Vue Router / axios
- **MCP**：Node.js + 官方 `@modelcontextprotocol/sdk`（stdio，独立目录 mcp-server/）
- **工程化**：Docker Compose / Nginx / GitHub Actions

## 目录结构
```
kb-platform/
├── backend/              Spring Boot 后端（端口 8080）
├── frontend/             Vue3 前端（开发端口 5173，/api 由 Vite 代理转发）
├── docker/               中间件编排（Redis / RabbitMQ / Milvus / MinIO）
├── mcp-server/           MCP Server（Node，把检索/问答暴露给 DSH / Codex）
├── docs/                 规格（SPEC.md）、项目介绍（PROJECT_INTRO.md）、验收清单（CHECKLIST.md）
├── .env                  密钥（不入库）；模板见 .env.example
└── README.md             启动与构建说明
```

## 环境要求
| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 21 | 本机 `D:\RJ\jdk21` |
| Node.js | 20+ | 本机 v24 |
| Maven | 3.9+ | 本机 `D:\RJ\Maven\apache-maven-3.9.4`（未加入 PATH） |
| MySQL | 8.0 | 本机安装，端口 3306 |
| Docker Desktop | 最新 | 跑 Redis / RabbitMQ / Milvus / MinIO |

## 快速开始

### 1. 启动中间件（需先打开 Docker Desktop）
```bash
cd docker
docker compose up -d
```
| 服务 | 端口 | 账号 |
|---|---|---|
| Redis | 6379 | 无 |
| RabbitMQ | 5672 / 15672 | admin / admin |
| Milvus | 19530 | 无 |
| MinIO（S3 兼容存储） | 9100 / 9101 | minioadmin / minioadmin |

> 存储镜像说明：官方 `minio/minio` 已于 2026 年从 Docker Hub 下架（社区版改为只发源码），
> compose 里改用社区维护、协议完全兼容的 **`pgsty/silo`**（MinIO 的 fork），
> S3 API 与 bucket 用法不变，后端照旧用 MinIO SDK。Web 控制台：<http://localhost:9101>。

### 2. 建库（只需一次）
```sql
CREATE DATABASE kb_platform DEFAULT CHARACTER SET utf8mb4;
```
> Flyway 会在后端启动时自动建表，不需要手工建表。迁移脚本位置：`backend/src/main/resources/db/migration`。

### 3. 配置密钥
把 `.env.example` 复制成根目录 `.env`，填真 key（**不要提交**）：
```bash
cp .env.example .env
```
`.env.example` 里只有两个 AI key，**MySQL 这一段需要你自己补上**（本机账号密码按实际情况改）：
```properties
DEEPSEEK_API_KEY=            # 对话模型 DeepSeek
SILICONFLOW_API_KEY=         # 向量模型 硅基流动 BGE-M3
MYSQL_HOST=localhost
MYSQL_PORT=3306
MYSQL_DATABASE=kb_platform
MYSQL_USERNAME=root
MYSQL_PASSWORD=你的本机密码
JWT_SECRET=改成你自己的随机串（至少32字节）
```
后端通过 `spring.config.import` 把根目录 `.env` 当 properties 读入，前端零 key。

### 4. 启动后端

在**项目根目录** `C:\Users\y1225\Desktop\kb-platform` 打开 cmd，执行：

```bat
set JAVA_HOME=D:\RJ\jdk21
D:\RJ\Maven\apache-maven-3.9.4\bin\mvn.cmd -f backend\pom.xml spring-boot:run
```
启动成功的标志：控制台出现 `Tomcat started on port 8080` 和 `Started KbPlatformApplication`；停止按 `Ctrl + C`。
- 健康检查：<http://localhost:8080/health>
- 接口文档：<http://localhost:8080/doc.html>

### 5. 启动前端
```bash
cd frontend
npm install
npm run dev
```
访问 <http://localhost:5173>，首页会显示后端连通状态。

## 已实现接口（进度）

### 认证授权（阶段 1）
| 方法 | 路径 | 说明 | 是否需要登录 |
|---|---|---|---|
| POST | `/api/auth/register` | 注册，默认分配 USER 角色 | 否 |
| POST | `/api/auth/login` | 登录，返回 `{ token, user }` | 否 |
| GET | `/api/auth/me` | 当前用户信息（含邮箱、角色） | 是 |
| PUT | `/api/auth/me` | 修改用户名 / 昵称 / 邮箱（用户名 3-20 位字母数字下划线、唯一） | 是 |
| PUT | `/api/auth/password` | 修改密码（校验原密码） | 是 |
| POST | `/api/auth/logout` | 登出（服务端无状态，前端清 token） | 是 |

- 当前演示账号：`admin / 123456`（ADMIN）、`demo / 123456`（USER），数据说明见 [docs/CHECKLIST.md](docs/CHECKLIST.md)
- 权限规则：`/api/admin/**` 仅 ADMIN；其余接口登录即可
- 无 token 访问受保护接口 → 401；普通用户访问 /api/admin/** → 403；账号被禁用 → 403

### 用户管理（阶段 2，仅 ADMIN）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/users` | 分页列表（`pageNum` / `pageSize` / `keyword`） |
| POST | `/api/admin/users` | 新增用户（不传角色默认 USER） |
| PUT | `/api/admin/users/{id}` | 编辑用户（用户名可改、需唯一；密码留空表示不改） |
| DELETE | `/api/admin/users/{id}` | 删除用户（逻辑删除 + 清空角色绑定） |
| PUT | `/api/admin/users/{id}/status` | 禁用 / 启用 |
| PUT | `/api/admin/users/{id}/roles` | 分配角色（全量替换） |
| GET | `/api/admin/roles` | 角色列表（固定 ADMIN / USER，用于分配角色） |

> 保护规则：不能删除/禁用当前登录用户，不能修改自己的角色。
>
> 角色模型：系统**固定 ADMIN / USER 两种角色**（Flyway 初始化），不提供角色增删改；只保留 `GET /api/admin/roles` 供"用户管理 → 分配角色"把用户提升为管理员。

### 管理后台页面（阶段 2）
| 路由 | 页面 |
|---|---|
| `/admin/login` | 管理员登录（当前演示数据 admin / 123456） |
| `/admin/dashboard` | 数据概览（用户数 / 知识库数 / 文档数 / 问答数） |
| `/admin/users` | 用户管理（搜索、分页、新增、编辑、删除、分配角色、禁用/启用） |

### 知识库 / 分类 / 标签 / 文档（阶段 3）
| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/kb` | 知识库分页列表（公开库 + 自己的私有库；ADMIN 看全部） |
| GET | `/api/kb/{id}` | 知识库详情 |
| POST | `/api/kb` | 创建知识库（owner 为当前用户） |
| PUT | `/api/kb/{id}` | 编辑（仅 owner / ADMIN） |
| DELETE | `/api/kb/{id}` | 删除（级联分类、文档、对象存储文件） |
| GET | `/api/category?kbId=` | 分类树 |
| POST | `/api/category` | 新增分类（parentId=0 为顶级） |
| PUT | `/api/category/{id}` | 编辑分类 |
| DELETE | `/api/category/{id}` | 删除分类（级联子分类，文档分类置空） |
| GET | `/api/tag` | 标签列表 |
| POST | `/api/tag` | 新增标签（名称唯一） |
| DELETE | `/api/tag/{id}` | 删除标签（同时删文档-标签关联） |
| POST | `/api/doc/upload` | multipart 上传：file + kbId + categoryId? + tags?（逗号分隔）+ title?（留空取文件名） |
| GET | `/api/doc` | 文档分页列表（kbId / categoryId / status / keyword / mine） |
| GET | `/api/doc/{id}` | 文档详情（含纯文本预览与预签名下载地址） |
| PUT | `/api/doc/{id}` | 编辑标题 / 分类 / 标签 |
| DELETE | `/api/doc/{id}` | 删除文档（含对象存储文件与标签关联） |
| GET | `/api/doc/search?keyword=` | 关键词搜索（标题 + 内容，最多 50 条） |

> 可见性：`is_public=1` 所有人可见；私有库仅 owner 和 ADMIN 可见/可操作。

### 文档处理流水线（阶段 4）
```
上传 → 存对象存储 → 写 kb_document(status=0) → 事务提交后发 MQ 消息 {docId}
     → 消费者：Tika 解析 → 500 字/重叠 50 字切片 → BGE-M3 向量化(1024 维)
     → 写 kb_chunk + Milvus(kb_chunks) → 更新 status=1、chunk_count、content
失败 → status=2
```
- 队列：`doc.process`（RabbitMQ，JSON 消息体）
- 向量库：Milvus `kb_chunks`（field：id/doc_id/chunk_index/content/vector，metric=COSINE，走 RESTful API）
- 前端在"处理中"时每 2 秒轮询文档状态，直到变为已完成 / 失败
- 需要的环境变量（有默认值，可用 .env 覆盖）：`RABBITMQ_HOST/PORT/USERNAME/PASSWORD`、`MILVUS_BASE_URL`、`SILICONFLOW_API_KEY`、`SILICONFLOW_EMBEDDING_MODEL`

### 管理后台（阶段 2 / 优化）
| 路由 | 页面 |
|---|---|
| `/admin/login` | 管理员登录 |
| `/admin/dashboard` | 数据概览（用户数 / 知识库数 / 文档数 / 问答数，实时统计） |
| `/admin/users` | 用户管理（增删改、禁用、分配角色） |
| `/admin/kbs` | 知识库管理（全部知识库的增删改） |
| `/admin/docs` | 文档管理（按知识库/状态/关键词筛选，整行点击进详情，支持编辑/删除） |

> 接口：`GET /api/admin/stats` 返回四个计数（仅 ADMIN）。

### AI 问答（阶段 5）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/qa/ask` | 提问，**SSE 流式**返回；body：`{question, kbId?}` |
| POST | `/api/qa/search` | 纯向量检索（MCP / 外部集成用，不做 LLM） |
| GET | `/api/qa/records` | 问答历史（**仅本人**，管理员也不可查看他人记录） |
| DELETE | `/api/qa/records/{id}` | 删除自己的一条问答记录 |

**RAG 流水线**
```
问题 → BGE-M3 向量化（1024 维）
     → Milvus 检索 top-5（COSINE，可按 kbId 过滤）
     → 拼 Prompt：系统提示（只根据资料回答）+ 【资料1..5】 + 问题
     → DeepSeek deepseek-chat 流式生成（LangChain4j）
     → SSE 逐段推送 {"type":"token","content":"..."}
     → 结束后推送 {"type":"refs","refs":[{docId,title,snippet}]} + {"type":"done"}
     → 写入 kb_qa_record（问题/答案/引用 JSON）
```
> SSE 请求需要带 `Authorization` 头，所以前端用 `fetch` 读流而不是浏览器 `EventSource`（后者不能加请求头）。

### Agent 工具调用（阶段 6）
| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/agent/chat` | Agent 对话，**SSE 流式**；body：`{message}` |
| GET | `/api/agent/records` | 智能助手历史（仅本人，分页） |
| DELETE | `/api/agent/records/{id}` | 删除自己的一条智能助手记录 |

**三个工具（Function Calling）**
| 工具 | 参数 | 作用 |
|---|---|---|
| `summarizeCategory` | `categoryId` | 汇总该分类（含子分类）下所有文档的主要内容 |
| `compareDocs` | `docId1`, `docId2` | 返回两篇文档内容，供模型做对比 |
| `listRecentDocs` | `limit`（默认 10） | 列出最近更新的文档（id / 标题 / 知识库 / 时间） |

**事件格式**：`{type:token}` 文本片段、`{type:tool,name,result}` 工具调用、`{type:done}` 结束、`{type:error}`
> 工具会按当前用户的可见性过滤数据；工具执行线程没有 SecurityContext，所以用户身份在创建工具实例时传入。

### MCP Server（阶段 6.5）
把知识库的「向量检索 + RAG 问答」通过 [MCP 协议](https://modelcontextprotocol.io) 暴露给外部 AI（DSH / Codex）。

| 工具 | 参数 | 作用 |
|---|---|---|
| `list_knowledge_bases` | 无 | 列出当前账号可见的知识库 |
| `search_knowledge_base` | `query` / `kbId?` / `topK?` | 向量语义检索，返回片段 + 相似度 |
| `ask_knowledge_base` | `question` / `kbId?` | RAG 问答，返回答案 + 引用出处 |

**启动方式**：`cd mcp-server && npm install && node src/index.js`（stdio 传输，由 MCP 客户端拉起）
**本地自测**：`cd mcp-server && node test/inmemory.mjs`
**配置示例**：见 [mcp-server/README.md](mcp-server/README.md)

> MCP Server 不实现任何检索逻辑，只调用后端已有的接口；权限沿用同一套 JWT 与可见性校验。

### 用户端页面（阶段 3 / 5 / 6）
| 路由 | 页面 |
|---|---|
| `/login` | 用户登录（用户端页面都要求登录） |
| `/register` | 用户注册（注册后是普通用户） |
| `/` | 知识库列表（搜索、分页、新建知识库） |
| `/kb/:id` | 知识库详情（编辑/删除知识库、分类管理、文档上传/编辑/删除，整行点击进文档） |
| `/doc/:id` | 文档详情（标题 + 文件信息说明、下载原文件、内容预览） |
| `/qa` | AI 问答（选库提问、流式回答、引用出处可点击跳转、历史记录查看与删除，进入自动恢复最近对话） |
| `/profile` | 用户中心（改用户名/昵称/邮箱、改密码，我的知识库 / 我上传的文档可编辑、删除，文档可跳转所属知识库） |
| `/agent` | 智能助手（Function Calling 工具调用、历史记录查看与删除，进入自动恢复最近对话） |

## 统一约定
- 响应体：`{ code, message, data }`，code=0 成功，400 参数错 / 401 未认证 / 403 无权限 / 500 服务错，HTTP 状态码同步
- 分页：参数 `pageNum`（默认 1）、`pageSize`（默认 10），返回 `{ total, list }`
- 请求前缀：前端统一 `/api`，开发期由 Vite proxy 转发到 8080，后端不配 CORS
- 数据库变更：只许新增 Flyway 脚本，不改已执行过的脚本

## 命令行启动与构建（本项目不用 IDE）

用的就是**你本机已有的 Maven**，项目里不再带一套：

| 东西 | 本机位置 |
|---|---|
| JDK | `D:\RJ\jdk21`（用环境变量 `JAVA_HOME` 指定） |
| Maven | `D:\RJ\Maven\apache-maven-3.9.4`（没加进 PATH，所以命令写全路径） |
| 依赖仓库 | `D:\RJ\Maven\mvn_repo`（`conf/settings.xml` 里用 `<localRepository>` 固定；IDEA 的 Maven 设置也用同一个） |
| 镜像 | `conf/settings.xml` 里的阿里云 `https://maven.aliyun.com/repository/public` |

**以下命令都在项目根目录执行**；每次新开 cmd 窗口先 `set JAVA_HOME=D:\RJ\jdk21`（只对当前窗口有效）。

> 本机的 `java` 已经在 PATH 里（`D:\RJ\jdk21`），所以不设 `JAVA_HOME` 其实也能跑；写上更保险，换电脑时这一条是必须的。

| 操作 | 命令 |
|---|---|
| 启动后端 | `D:\RJ\Maven\apache-maven-3.9.4\bin\mvn.cmd -f backend\pom.xml spring-boot:run` |
| 清理打包 | `D:\RJ\Maven\apache-maven-3.9.4\bin\mvn.cmd -f backend\pom.xml clean package` |
| 跑单元测试 | `D:\RJ\Maven\apache-maven-3.9.4\bin\mvn.cmd -f backend\pom.xml test` |
| 跑打好的 jar | `cd backend` → `java -jar target\kb-platform-backend.jar` |

| 前端（在 frontend 目录） | 命令 |
|---|---|
| 安装依赖 | `npm install` |
| 开发启动 | `npm run dev` |
| 类型检查 | `npm run type-check` |
| 生产构建 | `npm run build` |

| MCP Server（在 mcp-server 目录） | 命令 |
|---|---|---|
| 安装依赖 | `npm install` |
| 自测（InMemory） | `node test/inmemory.mjs` |
| 直接运行（stdio） | `node src/index.js` |

| 中间件（在 docker 目录） | 命令 |
|---|---|
| 启动 | `docker compose up -d` |
| 查看状态 | `docker compose ps` |
| 停止（数据保留） | `docker compose down` |
| 停止并删数据 | `docker compose down -v` |

> 如果哪天把 `D:\RJ\Maven\apache-maven-3.9.4\bin` 加进系统 PATH、把 `JAVA_HOME` 设成系统环境变量，
> 上面所有命令都能简化成 `mvn -f backend\pom.xml ...`。

### 换到别的电脑上怎么跑

| 步骤 | 做什么 |
|---|---|
| 1 | 装 JDK 21，设置 `JAVA_HOME` |
| 2 | 装 Maven 3.9+，在 `conf/settings.xml` 里配国内镜像（用 IDEA 自带的 Maven 也行） |
| 3 | `copy .env.example .env`，填两个 AI key + MySQL 账号密码 |
| 4 | MySQL 建库：`CREATE DATABASE kb_platform DEFAULT CHARACTER SET utf8mb4;` |
| 5 | `cd docker` → `docker compose up -d` |
| 6 | `cd backend` → `mvn spring-boot:run`（Flyway 自动建表） |
| 7 | `cd frontend` → `npm install` → `npm run dev` |

> 仓库里不含任何绝对路径；`.tools` 已删除，依赖仓库不进 Git，所以换电脑按上面 7 步就能跑起来。
