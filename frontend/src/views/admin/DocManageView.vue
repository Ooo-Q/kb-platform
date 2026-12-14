<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { NButton, NCard, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSelect, NSpace, NTag } from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules, SelectOption } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { categoryApi, docApi, kbApi, tagApi } from '@/api/kb'
import type { CategoryNode, DocInfo } from '@/api/kb'
import PageHeader from '@/components/PageHeader.vue'
import { useTableMaxHeight } from '@/composables/useTableMaxHeight'
import { message } from '@/utils/feedback'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const rows = ref<DocInfo[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const tableMaxHeight = useTableMaxHeight()
const keyword = ref('')
const kbId = ref<number | null>(-1)
const kbOptions = ref<SelectOption[]>([])
const status = ref<number | null>(-1)
const statusOptions: SelectOption[] = [
  { label: '全部状态', value: -1 },
  { label: '处理中', value: 0 },
  { label: '已完成', value: 1 },
  { label: '失败', value: 2 }
]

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
  pageSizes: [10, 20, 50, 100],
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
  { title: 'ID', key: 'id', width: 50 },
  {
    title: '标题',
    key: 'title',
    width: 170,
    render: (row) =>
      h(NButton, { text: true, type: 'primary', onClick: () => router.push('/doc/' + row.id) }, { default: () => row.title })
  },
  { title: '知识库', key: 'kbName', width: 140, render: (row) => row.kbName || '—' },
  { title: '类型', key: 'fileType', width: 70 },
  { title: '大小', key: 'fileSize', width: 90, render: (row) => formatSize(row.fileSize) },
  {
    title: '状态',
    key: 'status',
    width: 90,
    render: (row) => {
      const info = statusMap[row.status] ?? { text: '未知', type: 'default' as const }
      return h(NTag, { size: 'small', bordered: false, type: info.type }, { default: () => info.text })
    }
  },
  { title: '切片', key: 'chunkCount', width: 65 },
  { title: '上传时间', key: 'createTime', width: 180 },
  {
    title: () => h('span', { class: 'action-title' }, '操作'),
    key: 'actions',
    width: 150,
    render: (row) =>
      h(NSpace, { size: 4, class: 'action-group' }, () => [
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => void openEdit(row) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => void handleDelete(row) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
          default: () => '删除该文档？原文件与向量会一起清理'
        })
      ])
  }
])

function rowProps(row: DocInfo) {
  return {
    style: 'cursor: pointer',
    onClick: (event: MouseEvent) => {
      const target = event.target as HTMLElement
      if (target.closest('button') || target.closest('a')) {
        return
      }
      void router.push('/doc/' + row.id)
    }
  }
}

async function load() {
  loading.value = true
  try {
    const result = await docApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      kbId: kbId.value && kbId.value > 0 ? kbId.value : undefined,
      status: status.value === null || status.value < 0 ? undefined : status.value,
      keyword: keyword.value.trim() || undefined
    })
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

const showEdit = ref(false)
const editId = ref<number | null>(null)
const editForm = reactive({ title: '', categoryId: null as number | null, tagIds: [] as number[] })
const editFormRef = ref<FormInst | null>(null)
const editRules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }]
}
const editCategoryOptions = ref<SelectOption[]>([])
const editTagOptions = ref<SelectOption[]>([])
const savingEdit = ref(false)

function flattenCategories(nodes: CategoryNode[], depth = 0, out: SelectOption[] = []): SelectOption[] {
  for (const node of nodes) {
    out.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    flattenCategories(node.children, depth + 1, out)
  }
  return out
}

async function openEdit(row: DocInfo) {
  editId.value = row.id
  editForm.title = row.title
  editForm.categoryId = row.categoryId ?? null
  const [cats, tags] = await Promise.all([categoryApi.tree(row.kbId), tagApi.list()])
  editCategoryOptions.value = flattenCategories(cats)
  editTagOptions.value = tags.map((tag) => ({ label: tag.name, value: tag.id }))
  const nameToId = new Map(tags.map((tag) => [tag.name, tag.id]))
  editForm.tagIds = row.tags
    .map((name) => nameToId.get(name))
    .filter((value): value is number => typeof value === 'number')
  showEdit.value = true
}

async function submitEdit() {
  if (!editFormRef.value || editId.value === null) {
    return
  }
  try {
    await editFormRef.value.validate()
  } catch {
    return
  }
  savingEdit.value = true
  try {
    await docApi.update(editId.value, {
      title: editForm.title.trim(),
      categoryId: editForm.categoryId,
      tagIds: editForm.tagIds
    })
    message.success('保存成功')
    showEdit.value = false
    await load()
  } finally {
    savingEdit.value = false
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
  const queryStatus = Number(route.query.status)
  if (queryStatus === 0 || queryStatus === 1 || queryStatus === 2) {
    status.value = queryStatus
  }
  const result = await kbApi.list({ pageNum: 1, pageSize: 100 })
  kbOptions.value = [
    { label: '全部知识库', value: -1 },
    ...result.list.map((kb) => ({ label: kb.name, value: kb.id }))
  ]
  await load()
})
</script>

<template>
  <div class="page list-page">
    <PageHeader title="文档管理">
      <template #actions>
        <n-select
          v-model:value="kbId"
          :options="kbOptions"
          placeholder="全部知识库"
          clearable
          style="width: 170px"
          @update:value="pageNum = 1; load()"
        />
        <n-select
          v-model:value="status"
          :options="statusOptions"
          style="width: 120px"
          @update:value="pageNum = 1; load()"
        />
        <n-input
          v-model:value="keyword"
          placeholder="搜索标题/内容"
          clearable
          style="width: 200px"
          @keyup.enter="pageNum = 1; load()"
        />
        <n-button @click="pageNum = 1; load()">搜索</n-button>
      </template>
    </PageHeader>
    <n-card :bordered="false" class="page-card list-card">

    <n-data-table :max-height="tableMaxHeight" :scroll-x="1005"
      :columns="columns"
      :data="rows"
      :loading="loading"
      :pagination="pagination"
      :row-key="(row: DocInfo) => row.id"
      :row-props="rowProps"
      remote
    />
  </n-card>

    <n-modal v-model:show="showEdit" preset="card" title="编辑文档" style="width: 480px">
      <n-form ref="editFormRef" :model="editForm" :rules="editRules" label-placement="left" label-width="80">
        <n-form-item label="标题" path="title">
          <n-input v-model:value="editForm.title" maxlength="200" show-count />
        </n-form-item>
        <n-form-item label="分类">
          <n-select v-model:value="editForm.categoryId" :options="editCategoryOptions" clearable placeholder="可不选" />
        </n-form-item>
        <n-form-item label="标签">
          <n-select v-model:value="editForm.tagIds" multiple filterable :options="editTagOptions" placeholder="选择标签" />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showEdit = false">取消</n-button>
          <n-button type="primary" :loading="savingEdit" @click="submitEdit">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<style scoped>
.toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}


</style>