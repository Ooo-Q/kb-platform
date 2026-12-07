<script setup lang="ts">
import { nextTick, onMounted, reactive, ref } from 'vue'
import { NButton, NCard, NEmpty, NInput, NSelect, NSpace, NTag, NText } from 'naive-ui'
import type { SelectOption } from 'naive-ui'
import { kbApi } from '@/api/kb'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

interface QaRef {
  docId: number
  title: string
  snippet: string
}

interface QaMessage {
  role: 'user' | 'assistant'
  content: string
  refs: QaRef[]
  streaming?: boolean
}

const userStore = useUserStore()

const messages = ref<QaMessage[]>([])
const question = ref('')
const streaming = ref(false)
const kbOptions = ref<SelectOption[]>([])
const selectedKb = ref<number | null>(null)
const scrollRef = ref<HTMLElement | null>(null)

async function loadKbOptions() {
  const result = await kbApi.list({ pageNum: 1, pageSize: 100 })
  kbOptions.value = [
    { label: '全部知识库', value: 0 },
    ...result.list.map((kb) => ({ label: kb.name, value: kb.id }))
  ]
}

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
  messages.value.push({ role: 'user', content: text, refs: [] })
  const answer: QaMessage = reactive({ role: 'assistant', content: '', refs: [], streaming: true })
  messages.value.push(answer)
  streaming.value = true
  await scrollToBottom()

  try {
    const response = await fetch('/api/qa/ask', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${userStore.token}`
      },
      body: JSON.stringify({
        question: text,
        kbId: selectedKb.value && selectedKb.value > 0 ? selectedKb.value : null
      })
    })

    if (!response.ok || !response.body) {
      const text = await response.text().catch(() => '')
      throw new Error(text || `请求失败（${response.status}）`)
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
        let event: { type: string; content?: string; refs?: QaRef[]; message?: string }
        try {
          event = JSON.parse(payload)
        } catch {
          continue
        }
        if (event.type === 'token') {
          answer.content += event.content ?? ''
          await scrollToBottom()
        } else if (event.type === 'refs') {
          answer.refs = event.refs ?? []
        } else if (event.type === 'error') {
          message.error(event.message ?? 'AI 回答失败')
          if (!answer.content) {
            answer.content = '（回答失败）'
          }
        }
      }
    }
  } catch (error) {
    message.error(error instanceof Error ? error.message : '问答失败')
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

onMounted(async () => {
  await loadKbOptions()
})
</script>

<template>
  <div class="qa-page">
    <n-card :bordered="false" class="qa-card">
      <div class="qa-head">
        <n-space align="center">
          <n-text strong class="qa-title">AI 知识库问答</n-text>
          <n-tag size="small" :bordered="false" type="info">RAG · DeepSeek</n-tag>
        </n-space>
        <n-select
          v-model:value="selectedKb"
          :options="kbOptions"
          style="width: 220px"
          placeholder="全部知识库"
          clearable
        />
      </div>

      <div ref="scrollRef" class="chat">
        <n-empty
          v-if="messages.length === 0"
          description="问点什么吧，例如：保修期是多久？"
          size="small"
        />
        <div v-for="(item, index) in messages" :key="index" class="msg" :class="item.role">
          <div class="bubble">
            <div class="content">{{ item.content }}<span v-if="item.streaming" class="cursor">▌</span></div>
            <div v-if="item.refs.length > 0" class="refs">
              <n-text depth="3" class="refs-title">引用出处</n-text>
              <div v-for="(refItem, refIndex) in item.refs" :key="refIndex" class="ref">
                <n-tag size="tiny" :bordered="false" type="success">资料{{ refIndex + 1 }}</n-tag>
                <span class="ref-title">{{ refItem.title }}</span>
                <n-text depth="3" class="ref-snippet">{{ refItem.snippet }}</n-text>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div class="input-area">
        <n-input
          v-model:value="question"
          type="textarea"
          placeholder="输入问题，Enter 发送，Shift + Enter 换行"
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
.qa-page {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 200px);
  min-height: 420px;
}

.qa-card {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-height: 0;
  border-radius: 12px;
  background: #fff;
}

.qa-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 1px solid #eef0f3;
}

.qa-title {
  font-size: 16px;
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
  background: #2080f0;
  color: #fff;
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

.refs {
  margin-top: 10px;
  padding-top: 8px;
  border-top: 1px dashed #d9e1ec;
}

.refs-title {
  font-size: 12px;
}

.ref {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: 6px;
  margin-top: 6px;
  font-size: 12px;
}

.ref-title {
  font-weight: 600;
}

.ref-snippet {
  font-size: 12px;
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
