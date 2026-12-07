# kb-platform 企业知识库平台

一个前后端分离的企业知识库系统：上传文档，系统自动解析并向量化，支持自然语言问答（RAG）并带引用出处。

## 功能
- 认证授权（Spring Security + JWT + RBAC，单 token）
- 管理后台：用户 / 角色 / 知识库 / 文档管理
- 用户端：文档浏览、关键词搜索、AI 问答、上传
- AI：RAG 问答、Agent 工具调用

## 技术栈
- **后端**：Java 21 / Spring Boot 3.5.16 / Spring Security 6 / MyBatis-Plus 3.5.18 / MySQL 8 / Redis 7 / RabbitMQ / LangChain4j / Milvus / Tika / MinIO / Flyway / Knife4j
- **前端**：Vue 3 / Vite / TypeScript / Naive UI / Pinia / Vue Router / axios
- **工程化**：Docker Compose / Nginx / GitHub Actions

## 目录结构
```
kb-platform/
├── backend/              Spring Boot 后端（端口 8080）
├── frontend/             Vue3 前端（开发端口 5173，/api 由 Vite 代理转发）
├── docker/               中间件编排（Redis / RabbitMQ / Milvus / MinIO）
├── docs/                 需求与规格文档（SPEC.md）
├── .env                  密钥（不入库）；模板见 .env.example
└── .tools/               本地工具链（Maven 发行包、本地仓库，不入库）
```

## 环境要求
| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 21 | 本机 `D:\RJ\jdk21` |
| Node.js | 20+ | 本机 v24 |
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
JWT_SECRET=至少32字节的随机字符串（不填会使用开发默认值）
```
后端通过 `spring.config.import` 把根目录 `.env` 当 properties 读入，前端零 key。

### 4. 启动后端
```bash
cd backend
export JAVA_HOME="D:\RJ\jdk21"
../.tools/apache-maven-3.9.9/bin/mvn spring-boot:run
```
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
| POST | `/api/auth/logout` | 登出（服务端无状态，前端清 token） | 是 |
| GET | `/api/auth/me` | 当前用户信息 | 是 |

- 初始化账号：`admin / admin123`（Flyway 写入，ADMIN 角色；正式环境请改密码）
- 权限规则：`/api/admin/**` 仅 ADMIN；其余接口登录即可
- 无 token 访问受保护接口 → 401；普通用户访问 /api/admin/** → 403；账号被禁用 → 403

## 统一约定
- 响应体：`{ code, message, data }`，code=0 成功，400 参数错 / 401 未认证 / 403 无权限 / 500 服务错，HTTP 状态码同步
- 分页：参数 `pageNum`（默认 1）、`pageSize`（默认 10），返回 `{ total, list }`
- 请求前缀：前端统一 `/api`，开发期由 Vite proxy 转发到 8080，后端不配 CORS
- 数据库变更：只许新增 Flyway 脚本，不改已执行过的脚本

## 常用命令
| 操作 | 命令 |
|---|---|
| 后端打包 | `cd backend && ../.tools/apache-maven-3.9.9/bin/mvn -DskipTests package` |
| 后端测试 | `cd backend && ../.tools/apache-maven-3.9.9/bin/mvn test` |
| 前端类型检查 | `cd frontend && npm run type-check` |
| 前端构建 | `cd frontend && npm run build` |
| 中间件停止 | `cd docker && docker compose down` |

> Maven 说明：本机未安装全局 Maven，项目内 `.tools/apache-maven-3.9.9` 是本地发行包（已 gitignore），
> 并通过 `.tools/settings.xml` 使用阿里云镜像。若你自己装了 Maven，把 `../.tools/apache-maven-3.9.9/bin/mvn` 换成 `mvn` 即可。
