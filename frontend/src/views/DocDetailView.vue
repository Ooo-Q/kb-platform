<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { NButton, NCard, NDescriptions, NDescriptionsItem, NEmpty, NSpace, NTag, NText } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { docApi } from '@/api/kb'
import type { DocInfo } from '@/api/kb'

const route = useRoute()
const router = useRouter()
const docId = Number(route.params.id)

const doc = ref<DocInfo | null>(null)
const loading = ref(false)

const statusMap: Record<number, { text: string; type: 'warning' | 'success' | 'error' }> = {
  0: { text: '处理中', type: 'warning' },
  1: { text: '已完成', type: 'success' },
  2: { text: '失败', type: 'error' }
}

function formatSize(size: number) {
  if (size < 1024) {
    return `${size} B`
  }
  if (size < 1024 * 1024) {
    return `${(size / 1024).toFixed(1)} KB`
  }
  return `${(size / 1024 / 1024).toFixed(2)} MB`
}

let timer: ReturnType<typeof setInterval> | null = null

/** 处理中时每 2 秒轮询一次状态（SPEC：上传后前端轮询直到完成/失败） */
function startPolling() {
  if (timer) {
    return
  }
  timer = setInterval(async () => {
    await load()
    if (doc.value && doc.value.status !== 0) {
      stopPolling()
    }
  }, 2000)
}

function stopPolling() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

async function load() {
  loading.value = true
  try {
    doc.value = await docApi.detail(docId)
    if (doc.value?.status === 0) {
      startPolling()
    }
  } finally {
    loading.value = false
  }
}

function download() {
  if (doc.value?.downloadUrl) {
    window.open(doc.value.downloadUrl, '_blank')
  }
}

onMounted(load)
onUnmounted(stopPolling)
</script>

<template>
  <div class="page">
    <div class="head">
      <n-space align="center">
        <n-button quaternary size="small" @click="router.back()">← 返回</n-button>
        <h2>{{ doc?.title ?? '加载中…' }}</h2>
      </n-space>
      <n-space>
        <n-button v-if="doc?.kbId" size="small" @click="router.push(`/kb/${doc.kbId}`)">所属知识库</n-button>
        <n-button size="small" type="primary" :disabled="!doc?.downloadUrl" @click="download">下载原文件</n-button>
      </n-space>
    </div>

    <n-card :bordered="false" class="card" :loading="loading">
      <n-descriptions bordered :column="2" label-placement="left" size="small">
        <n-descriptions-item label="文件名">{{ doc?.fileName ?? '—' }}</n-descriptions-item>
        <n-descriptions-item label="类型">{{ doc?.fileType ?? '—' }}</n-descriptions-item>
        <n-descriptions-item label="大小">{{ doc ? formatSize(doc.fileSize) : '—' }}</n-descriptions-item>
        <n-descriptions-item label="上传时间">{{ doc?.createTime ?? '—' }}</n-descriptions-item>
        <n-descriptions-item label="状态">
          <n-tag
            v-if="doc"
            :type="statusMap[doc.status]?.type ?? 'default'"
            size="small"
            :bordered="false"
          >
            {{ statusMap[doc.status]?.text ?? '未知' }}
          </n-tag>
        </n-descriptions-item>
        <n-descriptions-item label="切片数">{{ doc?.chunkCount ?? 0 }}</n-descriptions-item>
        <n-descriptions-item label="标签" :span="2">
          <n-space v-if="doc && doc.tags.length > 0" :size="4">
            <n-tag v-for="tag in doc.tags" :key="tag" size="small" :bordered="false">{{ tag }}</n-tag>
          </n-space>
          <n-text v-else depth="3">无</n-text>
        </n-descriptions-item>
      </n-descriptions>
    </n-card>

    <n-card :bordered="false" class="card" title="内容预览">
      <pre v-if="doc?.content" class="preview">{{ doc.content }}</pre>
      <n-empty
        v-else
        description="文档尚未解析（阶段 4 接入 Tika 解析后，这里会显示纯文本）"
        size="small"
      />
    </n-card>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.head h2 {
  margin: 0;
  font-size: 20px;
}

.card {
  border-radius: 12px;
  background: #fff;
}

.preview {
  max-height: 480px;
  margin: 0;
  overflow: auto;
  white-space: pre-wrap;
  word-break: break-word;
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  color: #374151;
}
</style>
