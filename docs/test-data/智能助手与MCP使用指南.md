# 智能助手与MCP使用指南

速查：智能助手通过Function Calling调用分类汇总、文档对比和最近文档查询；MCP通过stdio提供list/search/ask三个工具。

## 一、智能助手

进入“智能助手”页面后直接提问。模型会根据问题选择工具：`summarizeCategory` 汇总分类下文档，`compareDocs` 对比两篇文档，`listRecentDocs` 查询最近上传文档。工具返回的真实业务数据会再交给模型组织回答。

## 二、MCP Server

MCP Server 位于 `mcp-server/`，使用 Node.js 和官方 SDK 实现，通过 stdio 与客户端通信。它暴露三个工具：

- `list_knowledge_bases`：列出当前账号可见的知识库；
- `search_knowledge_base`：执行向量语义检索；
- `ask_knowledge_base`：执行带引用的 RAG 问答。

## 三、DSH 配置

在 DSH 设置中进入“MCP 服务器管理”，添加本地命令类型的服务器：名称 `kb-platform`，命令为 Node 可执行文件，参数为 `mcp-server/src/index.js`，环境变量填写后端地址、账号和密码。具体步骤见仓库的 `mcp-server/README.md`。

## 四、权限与测试

MCP 复用后端的 JWT 认证、知识库可见性和限流规则。测试时先确保后端启动且知识库存在“已完成”文档，再在本地运行 `node test/client.mjs` 验证三个工具，或在 DSH 新会话中直接提问。
