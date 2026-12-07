/**
 * 无子进程联调：用 InMemoryTransport 把 server 和 client 连在同一个进程里。
 * 用法：node test/inmemory.mjs
 */
import { Client } from '@modelcontextprotocol/sdk/client/index.js'
import { InMemoryTransport } from '@modelcontextprotocol/sdk/inMemory.js'
import { createServer } from '../src/index.js'

const [clientTransport, serverTransport] = InMemoryTransport.createLinkedPair()
const server = createServer()
await server.connect(serverTransport)

const client = new Client({ name: 'kb-mcp-test', version: '1.0.0' })
await client.connect(clientTransport)

const tools = await client.listTools()
console.log('工具列表：', tools.tools.map((t) => t.name + ' (' + t.description.slice(0, 20) + '…)').join(' | '))

async function call(name, args) {
  const res = await client.callTool({ name, arguments: args })
  const text = (res.content || []).map((c) => c.text || '').join('\n')
  console.log('\n=== ' + name + ' ===' + (res.isError ? ' [ERROR]' : ''))
  console.log(text.slice(0, 600))
  return text
}

const list = await call('list_knowledge_bases', {})
const search = await call('search_knowledge_base', { query: '安装时端口被占用怎么办', topK: 3 })
const ask = await call('ask_knowledge_base', { question: '安装时端口被占用怎么办？' })

console.log('\n结果检查：')
console.log('  list 含知识库:', list.includes('产品手册库'))
console.log('  search 命中:', search.includes('片段 1'))
console.log('  ask 有答案:', ask.length > 10)
console.log('  ask 有引用:', ask.includes('引用出处'))

await client.close()
