<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { NButton, NEmpty, NScrollbar } from 'naive-ui'
import { useRoute } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { docApi } from '@/api/kb'
import type { DocInfo } from '@/api/kb'

const route = useRoute()
const docId = Number(route.params.id)

const doc = ref<DocInfo | null>(null)
const loading = ref(false)

const statusMap: Record<number, { text: string; type: 'warning' | 'success' | 'error' }> = {
  0: { text: '处理中', type: 'warning' },
  1: { text: '已完成', type: 'success' },
  2: { text: '失败', type: 'error' }
}

const docSubtitle = computed(() => {
  if (!doc.value) {
    return ''
  }
  return [
    doc.value.kbName,
    doc.value.fileType,
    formatSize(doc.value.fileSize),
    doc.value.createTime
  ]
    .filter((part) => part !== null && part !== undefined && part !== '')
    .join(' · ')
})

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
    <PageHeader
      :title="doc?.title ?? '加载中…'"
      :subtitle="docSubtitle"
      :back="doc?.kbId ? '/kb/' + doc.kbId : '/'"
      back-label="返回"
      align="center"
    >
      <template #tag>
        <span v-if="doc" class="visibility" :class="'s' + doc.status">
          {{ statusMap[doc.status]?.text ?? '未知' }}
        </span>
      </template>
      <template #actions>
        <n-button size="small" type="primary" :disabled="!doc?.downloadUrl" @click="download">下载原文件</n-button>
      </template>
    </PageHeader>

    <section class="card">
      <header class="card-head">内容预览</header>
      <div class="card-body">
        <n-scrollbar v-if="doc?.content" style="height: 100%">
          <pre class="preview">{{ doc.content }}</pre>
        </n-scrollbar>
        <n-empty
          v-else
          description="文档尚未解析完成，稍等片刻或检查处理状态"
          size="small"
        />
      </div>
    </section>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.visibility {
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 999px;
}

.visibility.s0 {
  background: #fff6ed;
  color: #b54708;
}

.visibility.s1 {
  background: #ecfdf3;
  color: #067647;
}

.visibility.s2 {
  background: #fef3f2;
  color: #b42318;
}

.card {
  border-radius: 14px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-xs);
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
  color: var(--ink-2);
}

/* 纵向撑满：内容预览卡片撑到页脚上方，内部滚动 */
.page {
  flex: 1;
  min-height: 0;
  gap: 16px;
  margin-top: -4px;
  overflow: hidden;
}

.page :deep(.page-header.page-header) {
  margin-bottom: 0 !important;
}

.page > .card {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
}

.page > .card :deep(.n-card__header) {
  flex: none;
}

.page > .card :deep(.n-card__content) {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
}

.preview {
  margin: 0;
  overflow: visible;
}

/* 正文：占满内容区，原生滚动；滚动条仅在鼠标进入卡片时显示 */
.preview {
  flex: none;
  max-height: calc(100vh - 330px);
  overflow-y: auto;
  scrollbar-width: thin;
  scrollbar-color: transparent transparent;
}

.page > .card:hover .preview {
  scrollbar-color: rgba(16, 18, 20, 0.18) transparent;
}

.preview::-webkit-scrollbar {
  width: 8px;
  height: 8px;
}

.preview::-webkit-scrollbar-track {
  background: transparent;
}

.preview::-webkit-scrollbar-thumb {
  background: transparent;
  border-radius: 8px;
}

.page > .card:hover .preview::-webkit-scrollbar-thumb {
  background: rgba(16, 18, 20, 0.18);
}

/* 与个人中心卡片同构：普通 section + n-scrollbar 撑满，悬停显示滚动条 */
.card {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  border-radius: 16px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-xs);
}

.card-head {
  flex: none;
  padding: 36px 48px 16px;
  font-size: 15px;
  font-weight: 650;
  color: var(--ink);
}

.card-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  padding: 20px 44px 44px 48px;
}

/* 给悬浮滚动条留位置，避免压住文字 */
.card-body :deep(.n-scrollbar-content) {
  padding-right: 10px;
}

.preview {
  flex: none;
  max-height: none;
  margin: 0;
  overflow: visible;
}
</style>
