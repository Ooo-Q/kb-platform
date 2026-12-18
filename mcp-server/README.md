# kb-platform MCP Server

把 kb-platform 已有的「向量检索 + RAG 问答」封装成 MCP 工具，让 DSH / Codex 等 MCP 客户端直接查询你的知识库。

> 这里**不重复实现任何检索逻辑**：MCP Server 只做协议适配，收到工具调用后去调后端已有的 REST 接口。

## 暴露的工具

| 工具 | 参数 | 作用 |
|---|---|---|
| `list_knowledge_bases` | 无 | 列出当前账号可见的知识库（拿到 kbId） |
| `search_knowledge_base` | `query`, `kbId?`, `topK?` | 向量语义检索，返回原文片段 + 相似度 |
| `ask_knowledge_base` | `question`, `kbId?` | RAG 问答，返回答案 + 引用出处 |

## 前置条件

1. 后端已启动（默认 `http://localhost:8080`）
2. 知识库里已有"已完成"状态的文档（否则检索不到内容）
3. Node.js 18+

## 安装

```bash
cd mcp-server
npm install
```

## 本地自测

```bash
node test/client.mjs
```

会依次调用三个工具并打印结果。

## 在 Codex 中配置

在 `~/.codex/config.toml`（或项目内的 `.codex/config.toml`）中加入：

```toml
[mcp_servers.kb-platform]
command = "node"
args = ["C:\\Users\\y1225\\Desktop\\kb-platform\\mcp-server\\src\\index.js"]
env = { KB_API_BASE = "http://localhost:8080", KB_USERNAME = "admin", KB_PASSWORD = "123456" }
```

启动或重启 Codex 后，在对话中让它"用 kb-platform 查一下安装端口怎么配"。

## 在 DSH 中配置

当前 DSH（0.3.0-rc.2）自带 MCP 管理器，最简单的配置方式是在界面中添加：

1. 确保后端已启动（`http://localhost:8080`）。
2. 打开 DSH 的 **设置 → MCP 服务器管理 → 添加 MCP 服务器**。
3. 按下表填写：

| 字段 | 值 |
|---|---|
| 名称 | `kb-platform` |
| 连接方式 | **本地命令**（不是 URL） |
| 命令 | `D:\RJ\nodejs\node.exe` |
| 参数 | `C:\Users\y1225\Desktop\kb-platform\mcp-server\src\index.js` |
| 环境变量 | `KB_API_BASE=http://localhost:8080`、`KB_USERNAME=admin`、`KB_PASSWORD=123456` |

4. 保存并启用，**新开一个会话**。
5. 在会话中问：**“用 kb-platform 列出我能访问的知识库”**。

同一名称（`serverName`）只保留一条配置，重复添加会导致其中一条加载失败。

配置成功后，DSH 会提供三个工具：

- `mcp__kb-platform__list_knowledge_bases`
- `mcp__kb-platform__search_knowledge_base`
- `mcp__kb-platform__ask_knowledge_base`

### 方式二：配置型 bundle（可选）

如果你的 DSH 版本没有内置 MCP 管理器，或需要把固定配置纳入版本管理，可以用配置型 bundle：`package.json` 通过 `dsh.bundle.patch` 指向 `cordis.patch.yml`，后者插入 `@deepseek-ai/dsh-mcp-client`（`transport: stdio`）。配置项与上表一致，其中 `env` 填同样的三个环境变量。

> 当前仓库测试数据的账号是 `admin` 和 `demo`，密码均为 `123456`。

## 环境变量

| 变量 | 默认值 | 说明 |
|---|---|---|
| `KB_API_BASE` | `http://localhost:8080` | 后端地址 |
| `KB_USERNAME` | `admin` | 登录账号（建议单独建一个只读账号） |
| `KB_PASSWORD` | `admin123` | 登录密码 |

## 安全说明

- 账号权限决定能看到什么：MCP 工具沿用后端同一套可见性校验，私有知识库不会因为走 MCP 就泄露
- **不要把真实密码提交到 Git**：配置文件在 DSH/Codex 本地，不属于本仓库
- 生产环境建议单独建一个只读账号给 MCP 使用，并开启后端限流（问答 20 次/分钟、检索 60 次/分钟）
