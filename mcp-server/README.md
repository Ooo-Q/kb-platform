# kb-platform MCP Server

把 kb-platform 已有的「向量检索 + RAG 问答」封装成 MCP 工具，让 Cursor / Claude Desktop 等 MCP 客户端直接查询你的知识库。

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

## 在 Cursor 中配置

Cursor → Settings → MCP → Add new MCP server，写入：

```json
{
  "mcpServers": {
    "kb-platform": {
      "command": "node",
      "args": ["C:\\Users\\y1225\\Desktop\\kb-platform\\mcp-server\\src\\index.js"],
      "env": {
        "KB_API_BASE": "http://localhost:8080",
        "KB_USERNAME": "admin",
        "KB_PASSWORD": "admin123"
      }
    }
  }
}
```

配置后重启 Cursor，在对话框里就能让它"用 kb-platform 查一下安装端口怎么配"。

## 在 Claude Desktop 中配置

编辑 `claude_desktop_config.json`（Windows 路径：`%APPDATA%\Claude\claude_desktop_config.json`），内容同上。

## 环境变量

| 变量 | 默认值 | 说明 |
|---|---|---|
| `KB_API_BASE` | `http://localhost:8080` | 后端地址 |
| `KB_USERNAME` | `admin` | 登录账号（建议单独建一个只读账号） |
| `KB_PASSWORD` | `admin123` | 登录密码 |

## 安全说明

- 账号权限决定能看到什么：MCP 工具沿用后端同一套可见性校验，私有知识库不会因为走 MCP 就泄露
- **不要把真实密码提交到 Git**：配置文件在 Cursor/Claude 本地，不属于本仓库
- 生产环境建议单独建一个只读账号给 MCP 使用，并开启后端限流（问答 20 次/分钟、检索 60 次/分钟）
