<script setup lang="ts">
import { nextTick, reactive, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NSpace, NTag, NText } from 'naive-ui'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

interface ToolCall {
  name: string
  result: string
}

interface AgentMessage {
  role: 'user' | 'assistant'
  content: string
  tools: ToolCall[]
  streaming?: boolean
}

const userStore = useUserStore()

const messages = ref<AgentMessage[]>([])
const question = ref('')
const streaming = ref(false)
const scrollRef = ref<HTMLElement | null>(null)

async function scrollToBottom() {
  await nextTick()
  if (scrollRef.value) {
    scrollRef.value.scrollTop = scrollRef.value.scrollHeight
  }
}

async function ask() {
  const text = question.value.trim()
  if (!text || streaming.value) {
    return
  }
  question.value = ''
  messages.value.push({ role: 'user', content: text, tools: [] })
  const answer: AgentMessage = reactive({ role: 'assistant', content: '', tools: [], streaming: true })
  messages.value.push(answer)
  streaming.value = true
  await scrollToBottom()

  try {
    const response = await fetch('/api/agent/chat', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${userStore.token}`
      },
      body: JSON.stringify({ message: text })
    })

    if (!response.ok || !response.body) {
      throw new Error(`请求失败（${response.status}）`)
    }

    const reader = response.body.getReader()
    const decoder = new TextDecoder()
    let buffer = ''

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
        const payload = line.slice(5).trim()
        if (!payload) {
          continue
        }
        let event: { type: string; content?: string; name?: string; result?: string; message?: string }
        try {
          event = JSON.parse(payload)
        } catch {
          continue
        }
        if (event.type === 'token') {
          answer.content += event.content ?? ''
          await scrollToBottom()
        } else if (event.type === 'tool') {
          answer.tools.push({ name: event.name ?? 'tool', result: event.result ?? '' })
          await scrollToBottom()
        } else if (event.type === 'error') {
          message.error(event.message ?? 'Agent 回答失败')
          if (!answer.content) {
            answer.content = '（回答失败）'
          }
        }
      }
    }
  } catch (error) {
    message.error(error instanceof Error ? error.message : 'Agent 对话失败')
    if (!answer.content) {
      answer.content = '（回答失败）'
    }
  } finally {
    answer.streaming = false
    streaming.value = false
    await scrollToBottom()
  }
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    void ask()
  }
}
</script>

<template>
  <div class="agent-page">
    <n-card :bordered="false" class="agent-card">
      <div class="agent-head">
        <n-space align="center">
          <n-text strong class="agent-title">智能助手（Agent）</n-text>
          <n-tag size="small" :bordered="false" type="warning">Function Calling</n-tag>
        </n-space>
        <n-text depth="3" class="tip">可以试试：最近上传了哪些文档？ / 总结分类 id=9 下的文档 / 对比文档 id=14 和 id=15</n-text>
      </div>

      <div ref="scrollRef" class="chat">
        <n-empty
          v-if="messages.length === 0"
          description="我可以调用工具查数据库：汇总分类、对比文档、列最近更新"
          size="small"
        />
        <div v-for="(item, index) in messages" :key="index" class="msg" :class="item.role">
          <div class="bubble">
            <div v-if="item.tools.length > 0" class="tools">
              <n-tag
                v-for="(tool, toolIndex) in item.tools"
                :key="toolIndex"
                size="tiny"
                :bordered="false"
                type="warning"
              >
                🔧 调用工具：{{ tool.name }}
              </n-tag>
            </div>
            <div class="content">{{ item.content }}<span v-if="item.streaming" class="cursor">▌</span></div>
          </div>
        </div>
      </div>

      <div class="input-area">
        <n-input
          v-model:value="question"
          type="textarea"
          placeholder="告诉我想查什么，Enter 发送，Shift + Enter 换行"
          :autosize="{ minRows: 2, maxRows: 5 }"
          :disabled="streaming"
          @keydown="handleKeydown"
        />
        <n-button type="primary" :loading="streaming" class="send-btn" @click="ask">发送</n-button>
      </div>
    </n-card>
  </div>
</template>

<style scoped>
.agent-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 196px);
  min-height: 460px;
  width: 100%;
}

.agent-card {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  border-radius: 16px;
  border: 1px solid var(--border);
  background: #fff;
  box-shadow: var(--shadow-xs);
}

.agent-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef0f3;
  flex-wrap: wrap;
}

.agent-title {
  font-size: 16px;
}

.tip {
  font-size: 12px;
}

.chat {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 16px 4px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.msg {
  display: flex;
}

.msg.user {
  justify-content: flex-end;
}

.bubble {
  max-width: 86%;
  padding: 10px 14px;
  border-radius: 12px;
  background: #f3f6fb;
}

.msg.user .bubble {
  background: var(--brand);
  color: #fff;
}

.tools {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.content {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.7;
}

.cursor {
  animation: blink 1s step-start infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

.input-area {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  padding-top: 12px;
  border-top: 1px solid #eef0f3;
}

.send-btn {
  height: 40px;
}
</style>
