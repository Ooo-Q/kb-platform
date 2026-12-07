<script setup lang="ts">
import { computed, h, onMounted, ref } from 'vue'
import { NButton, NCard, NDataTable, NInput, NPopconfirm, NSelect, NSpace, NTag } from 'naive-ui'
import type { DataTableColumns, SelectOption } from 'naive-ui'
import { useRouter } from 'vue-router'
import { docApi, kbApi } from '@/api/kb'
import type { DocInfo } from '@/api/kb'
import { message } from '@/utils/feedback'

const router = useRouter()
const loading = ref(false)
const rows = ref<DocInfo[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const kbId = ref<number | null>(null)
const kbOptions = ref<SelectOption[]>([])

const statusMap: Record<number, { text: string; type: 'warning' | 'success' | 'error' }> = {
  0: { text: '处理中', type: 'warning' },
  1: { text: '已完成', type: 'success' },
  2: { text: '失败', type: 'error' }
}

function formatSize(size: number) {
  if (size < 1024) return size + ' B'
  if (size < 1024 * 1024) return (size / 1024).toFixed(1) + ' KB'
  return (size / 1024 / 1024).toFixed(2) + ' MB'
}

const pagination = computed(() => ({
  page: pageNum.value,
  pageSize: pageSize.value,
  itemCount: total.value,
  showSizePicker: true,
  pageSizes: [10, 20, 50],
  onChange: (page: number) => {
    pageNum.value = page
    void load()
  },
  onUpdatePageSize: (size: number) => {
    pageSize.value = size
    pageNum.value = 1
    void load()
  }
}))

const columns = computed<DataTableColumns<DocInfo>>(() => [
  { title: 'ID', key: 'id', width: 70 },
  {
    title: '标题',
    key: 'title',
    render: (row) =>
      h(NButton, { text: true, type: 'primary', onClick: () => router.push('/doc/' + row.id) }, { default: () => row.title })
  },
  { title: '知识库', key: 'kbName', width: 140, render: (row) => row.kbName || '—' },
  { title: '类型', key: 'fileType', width: 70 },
  { title: '大小', key: 'fileSize', width: 100, render: (row) => formatSize(row.fileSize) },
  {
    title: '状态',
    key: 'status',
    width: 100,
    render: (row) => {
      const info = statusMap[row.status] ?? { text: '未知', type: 'default' as const }
      return h(NTag, { size: 'small', bordered: false, type: info.type }, { default: () => info.text })
    }
  },
  { title: '切片', key: 'chunkCount', width: 70 },
  { title: '上传时间', key: 'createTime', width: 170 },
  {
    title: '操作',
    key: 'actions',
    width: 140,
    render: (row) =>
      h(NSpace, { size: 4 }, () => [
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => router.push('/doc/' + row.id) }, { default: () => '查看' }),
        h(NPopconfirm, { onPositiveClick: () => void handleDelete(row) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
          default: () => '删除该文档？原文件与向量会一起清理'
        })
      ])
  }
])

async function load() {
  loading.value = true
  try {
    const result = await docApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      kbId: kbId.value ?? undefined,
      keyword: keyword.value.trim() || undefined
    })
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

async function handleDelete(row: DocInfo) {
  try {
    await docApi.remove(row.id)
    message.success('删除成功')
    if (rows.value.length === 1 && pageNum.value > 1) {
      pageNum.value -= 1
    }
    await load()
  } catch {
    // 拦截器已提示
  }
}

onMounted(async () => {
  const result = await kbApi.list({ pageNum: 1, pageSize: 100 })
  kbOptions.value = result.list.map((kb) => ({ label: kb.name, value: kb.id }))
  await load()
})
</script>

<template>
  <n-card :bordered="false" class="page-card">
    <div class="toolbar">
      <n-space>
        <n-select
          v-model:value="kbId"
          :options="kbOptions"
          placeholder="全部知识库"
          clearable
          style="width: 200px"
          @update:value="pageNum = 1; load()"
        />
        <n-input
          v-model:value="keyword"
          placeholder="搜索标题/内容"
          clearable
          style="width: 220px"
          @keyup.enter="pageNum = 1; load()"
        />
        <n-button @click="pageNum = 1; load()">搜索</n-button>
      </n-space>
      <span class="count">共 {{ total }} 篇</span>
    </div>

    <n-data-table
      :columns="columns"
      :data="rows"
      :loading="loading"
      :pagination="pagination"
      :row-key="(row: DocInfo) => row.id"
      remote
    />
  </n-card>
</template>

<style scoped>
.page-card {
  border-radius: 12px;
  background: #fff;
}

.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}

.count {
  color: #909399;
  font-size: 13px;
}
</style>
