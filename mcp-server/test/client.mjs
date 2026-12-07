/**
 * 本地联调脚本：以 MCP 客户端身份启动 src/index.js，验证工具可用。
 * 用法：node test/client.mjs   （需先启动后端，且知识库有已完成向量化的文档）
 */
import { Client } from '@modelcontextprotocol/sdk/client/index.js'
import { StdioClientTransport } from '@modelcontextprotocol/sdk/client/stdio.js'

const transport = new StdioClientTransport({
  command: 'node',
  args: ['src/index.js'],
  env: {
    ...process.env,
    KB_API_BASE: process.env.KB_API_BASE || 'http://localhost:8080',
    KB_USERNAME: process.env.KB_USERNAME || 'admin',
    KB_PASSWORD: process.env.KB_PASSWORD || 'admin123'
  }
})

const client = new Client({ name: 'kb-mcp-test', version: '1.0.0' })
await client.connect(transport)
console.log('已连接 MCP server')

const tools = await client.listTools()
console.log('工具列表：', tools.tools.map((t) => t.name).join(', '))

async function call(name, args) {
  const res = await client.callTool({ name, arguments: args })
  const text = (res.content || []).map((c) => c.text || '').join('\n')
  console.log('\n=== ' + name + ' ===')
  console.log(text.slice(0, 700))
}

await call('list_knowledge_bases', {})
await call('search_knowledge_base', { query: '安装时端口被占用怎么办', topK: 3 })
await call('ask_knowledge_base', { question: '安装时端口被占用怎么办？' })

await client.close()
