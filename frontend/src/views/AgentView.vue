<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { NButton, NDrawer, NDrawerContent, NInput, NPopconfirm, NTag } from 'naive-ui'
import AppIcon from '@/components/AppIcon.vue'
import PageHeader from '@/components/PageHeader.vue'
import { useUserStore } from '@/stores/user'
import { agentApi } from '@/api/agent'
import type { AgentRecord } from '@/api/agent'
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
  /** 对应历史记录 id（用于删除同步） */
  recordId?: number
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
    if (answer.content && !answer.content.startsWith('（')) {
      await attachRecordId(answer, text)
    }
  }
}

const suggestions = [
  '最近上传了哪些文档？',
  '请总结分类 id=10 下的文档',
  '请对比文档 id=17 和 id=20'
]

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && !event.shiftKey) {
    event.preventDefault()
    void ask()
  }
}

const showHistory = ref(false)
const history = ref<AgentRecord[]>([])
const historyLoading = ref(false)

async function loadHistory() {
  historyLoading.value = true
  try {
    history.value = (await agentApi.records(1, 20)).list
  } finally {
    historyLoading.value = false
  }
}

function openHistory() {
  ;(document.activeElement as HTMLElement | null)?.blur()
  showHistory.value = true
  void loadHistory()
}

async function attachRecordId(answer: AgentMessage, questionText: string) {
  try {
    const result = await agentApi.records(1, 1)
    const latest = result.list[0]
    if (latest && latest.question === questionText) {
      answer.recordId = latest.id
    }
  } catch {
    // 忽略：拿不到 recordId 时不影响对话
  }
}

async function removeRecord(record: AgentRecord) {
  await agentApi.remove(record.id)
  history.value = history.value.filter((item) => item.id !== record.id)
  const index = messages.value.findIndex((item) => item.role === 'assistant' && item.recordId === record.id)
  if (index >= 0) {
    messages.value.splice(index > 0 && messages.value[index - 1].role === 'user' ? index - 1 : index, index > 0 && messages.value[index - 1].role === 'user' ? 2 : 1)
  }
  message.success('已删除')
}

function useRecord(record: AgentRecord) {
  messages.value = [
    { role: 'user', content: record.question, tools: [] },
    { role: 'assistant', content: record.answer ?? '', tools: record.tools ?? [], recordId: record.id }
  ]
  showHistory.value = false
  void scrollToBottom()
}

async function restoreConversation() {
  try {
    const result = await agentApi.records(1, 20)
    history.value = result.list
    const ordered = [...result.list].reverse()
    const restored: AgentMessage[] = []
    for (const record of ordered) {
      restored.push({ role: 'user', content: record.question, tools: [] })
      restored.push({ role: 'assistant', content: record.answer ?? '', tools: record.tools ?? [], recordId: record.id })
    }
    if (restored.length > 0) {
      messages.value = restored
      await scrollToBottom()
    }
  } catch {
    // 忽略：首次使用或后端异常
  }
}

onMounted(() => {
  void restoreConversation()
})
</script>

<template>
  <div class="chat-page">
    <PageHeader title="智能助手" subtitle="会自己判断要不要查数据：汇总分类、对比文档、列出最近更新" align="center">
      <template #tag>
        <n-tag size="small" :bordered="false" type="warning">Function Calling</n-tag>
      </template>
      <template #actions>
        <n-button quaternary @click="openHistory">
          <template #icon>
            <AppIcon name="refresh" :size="15" />
          </template>
          历史记录
        </n-button>
      </template>
    </PageHeader>

    <section class="chat-shell">
      <div ref="scrollRef" class="chat">
        <div v-if="messages.length === 0" class="chat-empty">
          <div class="empty-icon">
            <AppIcon name="bot" :size="22" />
          </div>
          <h3>智能助手</h3>
          <p>需要真实数据时我会先调用工具，再根据结果回答，不会编造</p>
          <div class="suggestions">
            <button
              v-for="item in suggestions"
              :key="item"
              type="button"
              class="suggestion"
              @click="question = item"
            >
              {{ item }}
            </button>
          </div>
        </div>

        <div v-for="(item, index) in messages" :key="index" class="msg" :class="item.role">
          <div class="bubble">
            <div v-if="item.tools.length > 0" class="tools">
              <span v-for="(tool, toolIndex) in item.tools" :key="toolIndex" class="tool-chip">
                <AppIcon name="bot" :size="13" />
                调用工具 · {{ tool.name }}
              </span>
            </div>
            <div class="content">{{ item.content }}<span v-if="item.streaming" class="cursor">▌</span></div>
          </div>
        </div>
      </div>

      <div class="composer">
        <n-input
          v-model:value="question"
          type="textarea"
          placeholder="告诉我想查什么，Enter 发送，Shift + Enter 换行"
          :autosize="{ minRows: 1, maxRows: 4 }"
          :disabled="streaming"
          @keydown="handleKeydown"
        />
        <n-button type="primary" :disabled="!question.trim()" :loading="streaming" @click="ask">
          发送
        </n-button>
      </div>
    </section>

    <n-drawer v-model:show="showHistory" :width="420" placement="right">
      <n-drawer-content title="对话历史" closable>
        <div v-if="history.length === 0" class="history-empty">
          <p>暂无历史记录</p>
        </div>
        <div
          v-for="record in history"
          :key="record.id"
          class="history-item"
          role="button"
          tabindex="0"
          @click="useRecord(record)"
          @keydown.enter="useRecord(record)"
        >
          <div class="history-top">
            <span class="history-question">{{ record.question }}</span>
            <n-popconfirm @positive-click="removeRecord(record)">
              <template #trigger>
                <n-button text size="tiny" type="error" @click.stop>删除</n-button>
              </template>
              删除这条记录？
            </n-popconfirm>
          </div>
          <span class="history-answer">{{ record.answer }}</span>
          <span class="history-meta">工具 {{ record.tools?.length ?? 0 }} 次 · {{ record.createTime }}</span>
        </div>
      </n-drawer-content>
    </n-drawer>
  </div>
</template>

<style scoped>
.chat-page {
  display: flex;
  height: calc(100vh - 159px);
  min-height: 520px;
  flex-direction: column;
  margin-top: -4px;
  gap: 16px;
  padding-top: 0;
}

/* 标题块与右侧按钮垂直居中，去掉页头自带下边距 */
.chat-page :deep(.page-header.page-header) {
  margin-bottom: 0 !important;
}

.chat-shell {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 16px;
  box-shadow: var(--shadow-xs);
}

.chat {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 22px 24px;
}

.chat-empty {
  margin: auto;
  max-width: 480px;
  text-align: center;
  color: var(--muted);
}

.empty-icon {
  display: inline-flex;
  height: 44px;
  width: 44px;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: #fff6ed;
  color: #b54708;
  margin-bottom: 12px;
}

.chat-empty h3 {
  margin: 0 0 6px;
  font-size: 15px;
  color: var(--ink);
}

.chat-empty p {
  margin: 0;
  font-size: 13px;
}

.suggestions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
  margin-top: 16px;
}

.suggestion {
  padding: 6px 12px;
  border: 1px solid var(--border);
  border-radius: 999px;
  background: var(--surface);
  color: var(--ink-2);
  font-size: 12.5px;
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.suggestion:hover {
  border-color: #d97706;
  color: #b54708;
  background: #fff9f2;
}

.msg {
  display: flex;
}

.msg.user {
  justify-content: flex-end;
}

.bubble {
  max-width: 88%;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1px solid #f0f1f4;
  background: #f7f8fa;
}

.msg.user .bubble {
  border-color: transparent;
  background: #16181d;
  color: #fff;
}

.tools {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  margin-bottom: 8px;
}

.tool-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 3px 9px;
  border-radius: 999px;
  background: #fff6ed;
  color: #b54708;
  font-size: 11.5px;
  font-weight: 500;
}

.content {
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
  line-height: 1.75;
}

.cursor {
  animation: blink 1s step-start infinite;
}

@keyframes blink {
  50% {
    opacity: 0;
  }
}

.composer {
  display: flex;
  align-items: flex-end;
  gap: 10px;
  padding: 14px 18px 16px;
  border-top: 1px solid var(--border);
  background: var(--surface);
}


/* 聊天区滚动条：细灰圆角，内容超出即显示（两端无箭头） */
.chat {
  scrollbar-width: auto;
  scrollbar-color: auto;
}

.chat::-webkit-scrollbar {
  width: 6px;
  height: 6px;
}

.chat::-webkit-scrollbar-button {
  display: none;
  width: 0;
  height: 0;
}

.chat::-webkit-scrollbar-track {
  background: transparent;
}

.chat::-webkit-scrollbar-thumb {
  background: rgba(0, 0, 0, 0.18);
  border-radius: 3px;
}

.chat::-webkit-scrollbar-thumb:hover {
  background: rgba(0, 0, 0, 0.3);
}

/* 滚动条内缩，避免顶到卡片圆角 */
.chat {
  margin: 10px 0;
  padding-right: 18px;
}

/* 历史记录抽屉（与 AI 问答一致） */
.history-empty {
  padding: 24px 0;
  text-align: center;
  color: var(--muted);
  font-size: 13px;
}

.history-item {
  display: flex;
  width: 100%;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 10px;
  padding: 12px 14px;
  border: 1px solid var(--border);
  border-radius: 12px;
  background: var(--surface);
  text-align: left;
  cursor: pointer;
}

.history-item:hover {
  border-color: var(--accent);
  background: #fafbff;
}

.history-question {
  font-size: 13.5px;
  font-weight: 600;
  color: var(--ink);
}

.history-answer {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
  font-size: 12.5px;
  color: var(--muted);
}

.history-meta {
  font-size: 11.5px;
  color: var(--muted-2);
}
.history-top {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}
</style>
