#!/usr/bin/env node
/**
 * kb-platform MCP Server
 *
 * 把已有的「向量检索 + RAG 问答」通过 HTTP 暴露成 MCP 标准工具，
 * 让 Cursor / Claude Desktop 等 MCP 客户端直接调用知识库。
 *
 * 本文件不实现任何检索或生成逻辑，只做协议适配：MCP tool call -> 后端 REST API。
 * 环境变量：
 *   KB_API_BASE 后端地址，默认 http://localhost:8080
 *   KB_USERNAME 登录账号，默认 admin
 *   KB_PASSWORD 登录密码，默认 admin123
 */
import { McpServer } from '@modelcontextprotocol/sdk/server/mcp.js'
import { StdioServerTransport } from '@modelcontextprotocol/sdk/server/stdio.js'
import { z } from 'zod'
import { fileURLToPath } from 'node:url'

const API_BASE = (process.env.KB_API_BASE || 'http://localhost:8080').replace(/\/$/, '')
const USERNAME = process.env.KB_USERNAME || 'admin'
const PASSWORD = process.env.KB_PASSWORD || 'admin123'

let token = null
let loginPromise = null

async function login() {
  if (loginPromise) {
    return loginPromise
  }
  loginPromise = (async () => {
    const res = await fetch(API_BASE + '/api/auth/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: USERNAME, password: PASSWORD })
    })
    const json = await res.json().catch(() => ({}))
    if (!res.ok || json.code !== 0) {
      throw new Error('登录后端失败：' + (json.message || res.status) + '（检查 KB_USERNAME / KB_PASSWORD）')
    }
    token = json.data.token
    return token
  })().finally(() => {
    loginPromise = null
  })
  return loginPromise
}

async function api(path, { method = 'GET', body } = {}, retry = true) {
  if (!token) {
    await login()
  }
  const res = await fetch(API_BASE + path, {
    method,
    headers: {
      ...(body ? { 'Content-Type': 'application/json' } : {}),
      Authorization: 'Bearer ' + token
    },
    body: body ? JSON.stringify(body) : undefined
  })
  if (res.status === 401 && retry) {
    token = null
    await login()
    return api(path, { method, body }, false)
  }
  const json = await res.json().catch(() => ({}))
  if (!res.ok || json.code !== 0) {
    throw new Error(json.message || 'HTTP ' + res.status)
  }
  return json.data
}

/** 调用后端的 SSE 问答接口，把流聚合成完整答案 */
async function askKnowledgeBase(question, kbId) {
  if (!token) {
    await login()
  }
  const res = await fetch(API_BASE + '/api/qa/ask', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + token },
    body: JSON.stringify({ question, kbId: kbId ?? null })
  })
  if (!res.ok || !res.body) {
    const text = await res.text().catch(() => '')
    throw new Error('问答失败：' + (text.slice(0, 200) || res.status))
  }
  const reader = res.body.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  let answer = ''
  let refs = []
  let error = null

  while (true) {
    const { done, value } = await reader.read()
    if (done) {
      break
    }
    buffer += decoder.decode(value, { stream: true })
    const parts = buffer.split('\n\n')
    buffer = parts.pop() ?? ''
    for (const part of parts) {
      const line = part.split('\n').find((item) => item.startsWith('data:'))
      if (!line) {
        continue
      }
      let event
      try {
        event = JSON.parse(line.slice(5).trim())
      } catch {
        continue
      }
      if (event.type === 'token') {
        answer += event.content ?? ''
      } else if (event.type === 'refs') {
        refs = event.refs ?? []
      } else if (event.type === 'error') {
        error = event.message
      }
    }
  }
  if (error) {
    throw new Error(error)
  }
  return { answer, refs }
}

function textResult(text) {
  return { content: [{ type: 'text', text }] }
}

function errorResult(message) {
  return { isError: true, content: [{ type: 'text', text: '调用失败：' + message }] }
}

export function createServer() {
  const server = new McpServer({
    name: 'kb-platform',
    version: '1.0.0'
  })

  registerTools(server)
  return server
}

function registerTools(server) {
  server.registerTool(
  'list_knowledge_bases',
  {
    title: '列出知识库',
    description: '列出当前账号可见的知识库（id、名称、文档数、是否公开）。需要 kbId 时可先调用它。',
    inputSchema: {}
  },
  async () => {
    try {
      const data = await api('/api/kb?pageNum=1&pageSize=100')
      const lines = (data.list || []).map(
        (kb) => '- id=' + kb.id + ' ' + kb.name + '（' + kb.docCount + ' 篇文档，' + (kb.isPublic === 1 ? '公开' : '私有') + '）'
      )
      return textResult(lines.length ? '可见知识库：\n' + lines.join('\n') : '当前账号没有可见的知识库')
    } catch (e) {
      return errorResult(e.message)
    }
  }
)

server.registerTool(
  'search_knowledge_base',
  {
    title: '语义检索知识库',
    description:
      '在知识库中做向量语义检索，返回最相关的文档片段（含文档标题、片段内容、相似度）。适合需要原文依据时使用。',
    inputSchema: {
      query: z.string().min(1).describe('检索内容，自然语言即可'),
      kbId: z.number().int().optional().describe('限定知识库 id，不传表示全库检索'),
      topK: z.number().int().min(1).max(20).optional().describe('返回条数，默认 5')
    }
  },
  async ({ query, kbId, topK }) => {
    try {
      const chunks = await api('/api/qa/search', { method: 'POST', body: { query, kbId, topK } })
      if (!chunks.length) {
        return textResult('没有检索到相关内容（可能是知识库为空，或文档尚未完成向量化）')
      }
      const blocks = chunks.map(
        (chunk, index) =>
          '【片段 ' + (index + 1) + '】《' + chunk.title + '》 (docId=' + chunk.docId + ', 相似度=' + chunk.score.toFixed(3) + ')\n' + chunk.content
      )
      return textResult('检索到 ' + chunks.length + ' 条相关内容：\n\n' + blocks.join('\n\n'))
    } catch (e) {
      return errorResult(e.message)
    }
  }
)

server.registerTool(
  'ask_knowledge_base',
  {
    title: '基于知识库问答',
    description:
      '在知识库上做 RAG 问答：检索相关片段后由大模型生成回答，并返回引用出处。适合需要"总结/解释"而不是原始片段时使用。',
    inputSchema: {
      question: z.string().min(1).describe('要问的问题'),
      kbId: z.number().int().optional().describe('限定知识库 id，不传表示全库问答')
    }
  },
  async ({ question, kbId }) => {
    try {
      const { answer, refs } = await askKnowledgeBase(question, kbId)
      const refLines = refs.length
        ? '\n\n引用出处：\n' +
          refs.map((ref, index) => '- 资料' + (index + 1) + '《' + ref.title + '》 ' + ref.snippet).join('\n')
        : ''
      return textResult(answer + refLines)
    } catch (e) {
      return errorResult(e.message)
    }
  }
  )
}

async function main() {
  const transport = new StdioServerTransport()
  await createServer().connect(transport)
  console.error('[kb-mcp] MCP server 已启动，后端地址：' + API_BASE)
}

const isEntry = process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]
if (isEntry) {
  main().catch((error) => {
    console.error('[kb-mcp] 启动失败：', error)
    process.exit(1)
  })
}