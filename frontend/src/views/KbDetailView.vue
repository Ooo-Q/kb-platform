<script setup lang="ts">
import { computed, h, onMounted, onUnmounted, reactive, ref } from 'vue'
import {
  NButton,
  NCard,
  NDataTable,
  NEmpty,
  NForm,
  NFormItem,
  NInput,
  NModal,
  NPopconfirm,
  NSelect,
  NSpace,
  NTag,
  NText,
  NTree,
  NUpload
} from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules, SelectOption, TreeOption, UploadFileInfo } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { categoryApi, docApi, kbApi, tagApi } from '@/api/kb'
import type { CategoryNode, DocInfo, KbInfo, TagInfo } from '@/api/kb'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const kbId = Number(route.params.id)

const kb = ref<KbInfo | null>(null)
const categories = ref<CategoryNode[]>([])
const tags = ref<TagInfo[]>([])
const docs = ref<DocInfo[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')
const selectedCategoryId = ref<number | null>(null)
const loading = ref(false)

const canManage = computed(() => {
  if (!kb.value) {
    return false
  }
  return userStore.isAdmin || kb.value.ownerId === userStore.user?.id
})

/** 分类树 → naive-ui TreeOption */
function toTreeOptions(nodes: CategoryNode[]): TreeOption[] {
  return nodes.map((node) => ({
    key: String(node.id),
    label: node.name,
    children: node.children.length > 0 ? toTreeOptions(node.children) : undefined
  }))
}

const treeData = computed(() => toTreeOptions(categories.value))
const selectedKeys = computed(() => (selectedCategoryId.value ? [String(selectedCategoryId.value)] : []))

/** 分类树 → 下拉选项（带层级前缀） */
function flatten(nodes: CategoryNode[], depth = 0, out: { label: string; value: number }[] = []) {
  for (const node of nodes) {
    out.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    flatten(node.children, depth + 1, out)
  }
  return out
}

const categoryOptions = computed<SelectOption[]>(() => [
  { label: '（顶级分类）', value: 0 },
  ...flatten(categories.value)
])

const categoryNameMap = computed(() => {
  const map = new Map<number, string>()
  for (const option of flatten(categories.value)) {
    map.set(option.value, option.label.trim())
  }
  return map
})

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

const columns = computed<DataTableColumns<DocInfo>>(() => [
  {
    title: '标题',
    key: 'title',
    render: (row) =>
      h(
        NButton,
        { text: true, type: 'primary', onClick: () => router.push(`/doc/${row.id}`) },
        { default: () => row.title }
      )
  },
  {
    title: '分类',
    key: 'categoryId',
    width: 140,
    render: (row) => (row.categoryId ? categoryNameMap.value.get(row.categoryId) ?? '—' : '—')
  },
  {
    title: '标签',
    key: 'tags',
    width: 160,
    render: (row) =>
      row.tags.length === 0
        ? '—'
        : h(NSpace, { size: 4 }, () => row.tags.map((tag) => h(NTag, { size: 'small', bordered: false }, { default: () => tag })))
  },
  { title: '大小', key: 'fileSize', width: 100, render: (row) => formatSize(row.fileSize) },
  {
    title: '状态',
    key: 'status',
    width: 100,
    render: (row) => {
      const info = statusMap[row.status] ?? { text: '未知', type: 'default' as const }
      return h(NTag, { size: 'small', type: info.type, bordered: false }, { default: () => info.text })
    }
  },
  { title: '上传时间', key: 'createTime', width: 170 },
  {
    title: '操作',
    key: 'actions',
    width: 150,
    render: (row) =>
      canManage.value
        ? h(NSpace, { size: 4 }, () => [
            h(NButton, { size: 'tiny', quaternary: true, onClick: () => openDocEdit(row) }, { default: () => '编辑' }),
            h(
              NPopconfirm,
              { onPositiveClick: () => void removeDoc(row) },
              {
                trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
                default: () => '确定删除该文档？原文件也会删除'
              }
            )
          ])
        : h(NButton, { size: 'tiny', quaternary: true, onClick: () => router.push(`/doc/${row.id}`) }, { default: () => '查看' })
  }
])

const pagination = computed(() => ({
  page: pageNum.value,
  pageSize: pageSize.value,
  itemCount: total.value,
  showSizePicker: true,
  pageSizes: [10, 20, 50],
  onChange: (page: number) => {
    pageNum.value = page
    void loadDocs()
  },
  onUpdatePageSize: (size: number) => {
    pageSize.value = size
    pageNum.value = 1
    void loadDocs()
  }
}))

async function loadKb() {
  kb.value = await kbApi.detail(kbId)
}

async function loadCategories() {
  categories.value = await categoryApi.tree(kbId)
}

async function loadTags() {
  tags.value = await tagApi.list()
}

let pollTimer: ReturnType<typeof setInterval> | null = null

/** 有文档还在"处理中"时，每 2 秒刷新一次列表 */
function syncPolling() {
  const hasProcessing = docs.value.some((doc) => doc.status === 0)
  if (hasProcessing && !pollTimer) {
    pollTimer = setInterval(() => {
      void loadDocs()
    }, 2000)
  } else if (!hasProcessing && pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

async function loadDocs() {
  loading.value = true
  try {
    const result = await docApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      kbId,
      categoryId: selectedCategoryId.value ?? undefined,
      keyword: keyword.value.trim() || undefined
    })
    docs.value = result.list
    total.value = result.total
    syncPolling()
  } finally {
    loading.value = false
  }
}

function selectCategory(keys: string[]) {
  selectedCategoryId.value = keys.length > 0 ? Number(keys[0]) : null
  pageNum.value = 1
  void loadDocs()
}

function resetCategory() {
  selectedCategoryId.value = null
  pageNum.value = 1
  void loadDocs()
}

/* ---------- 分类新建 / 编辑 / 删除 ---------- */
const showCategoryForm = ref(false)
const categoryEditingId = ref<number | null>(null)
const categoryForm = reactive({ name: '', parentId: 0 })
const categoryFormRef = ref<FormInst | null>(null)
const categoryRules: FormRules = {
  name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }]
}

function openCategoryCreate(parentId = 0) {
  categoryEditingId.value = null
  categoryForm.name = ''
  categoryForm.parentId = parentId
  showCategoryForm.value = true
}

function openCategoryEdit(node: CategoryNode) {
  categoryEditingId.value = node.id
  categoryForm.name = node.name
  categoryForm.parentId = node.parentId
  showCategoryForm.value = true
}

async function submitCategory() {
  if (!categoryFormRef.value) {
    return
  }
  try {
    await categoryFormRef.value.validate()
  } catch {
    return
  }
  if (categoryEditingId.value === null) {
    await categoryApi.create({ kbId, name: categoryForm.name.trim(), parentId: categoryForm.parentId })
    message.success('分类已创建')
  } else {
    await categoryApi.update(categoryEditingId.value, {
      kbId,
      name: categoryForm.name.trim(),
      parentId: categoryForm.parentId
    })
    message.success('分类已保存')
  }
  showCategoryForm.value = false
  await loadCategories()
  await loadDocs()
}

async function removeCategory(node: CategoryNode) {
  await categoryApi.remove(node.id)
  message.success('分类已删除')
  if (selectedCategoryId.value === node.id) {
    selectedCategoryId.value = null
  }
  await loadCategories()
  await loadDocs()
}

function renderSuffix({ option }: { option: TreeOption }) {
  if (!canManage.value) {
    return null
  }
  const node = findNode(categories.value, Number(option.key))
  if (!node) {
    return null
  }
  return h(NSpace, { size: 2 }, () => [
    h(NButton, { size: 'tiny', text: true, onClick: () => openCategoryEdit(node) }, { default: () => '改' }),
    h(
      NPopconfirm,
      { onPositiveClick: () => void removeCategory(node) },
      {
        trigger: () => h(NButton, { size: 'tiny', text: true, type: 'error' }, { default: () => '删' }),
        default: () => '删除该分类？子分类会一起删除'
      }
    )
  ])
}

function findNode(nodes: CategoryNode[], id: number): CategoryNode | null {
  for (const node of nodes) {
    if (node.id === id) {
      return node
    }
    const found = findNode(node.children, id)
    if (found) {
      return found
    }
  }
  return null
}

/* ---------- 上传文档 ---------- */
const showUpload = ref(false)
const uploadFile = ref<File | null>(null)
const uploadForm = reactive({ categoryId: null as number | null, tags: '' })
const uploadSubmitting = ref(false)

function openUpload() {
  uploadFile.value = null
  uploadForm.categoryId = selectedCategoryId.value
  uploadForm.tags = ''
  showUpload.value = true
}

function handleFileChange(data: { fileList: UploadFileInfo[] }) {
  const file = data.fileList[0]?.file ?? null
  uploadFile.value = file
}

async function submitUpload() {
  if (!uploadFile.value) {
    message.warning('请选择要上传的文件')
    return
  }
  uploadSubmitting.value = true
  try {
    await docApi.upload(uploadFile.value, kbId, uploadForm.categoryId, uploadForm.tags.trim() || undefined)
    message.success('上传成功，解析与向量化将在阶段 4 接入')
    showUpload.value = false
    await loadDocs()
  } finally {
    uploadSubmitting.value = false
  }
}

/* ---------- 编辑文档 ---------- */
const showDocForm = ref(false)
const docEditingId = ref<number | null>(null)
const docForm = reactive({ title: '', categoryId: null as number | null, tagNames: [] as string[] })
const docFormRef = ref<FormInst | null>(null)
const docRules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }]
}

const tagOptions = computed<SelectOption[]>(() => tags.value.map((tag) => ({ label: tag.name, value: tag.name })))

function openDocEdit(row: DocInfo) {
  docEditingId.value = row.id
  docForm.title = row.title
  docForm.categoryId = row.categoryId ?? null
  docForm.tagNames = [...row.tags]
  showDocForm.value = true
}

async function resolveTagIds(names: string[]): Promise<number[]> {
  const ids: number[] = []
  for (const raw of names) {
    const name = raw.trim()
    if (!name) {
      continue
    }
    const existing = tags.value.find((tag) => tag.name === name)
    if (existing) {
      ids.push(existing.id)
    } else {
      const created = await tagApi.create(name)
      tags.value.push(created)
      ids.push(created.id)
    }
  }
  return ids
}

async function submitDocEdit() {
  if (!docFormRef.value || docEditingId.value === null) {
    return
  }
  try {
    await docFormRef.value.validate()
  } catch {
    return
  }
  const tagIds = await resolveTagIds(docForm.tagNames)
  await docApi.update(docEditingId.value, {
    title: docForm.title.trim(),
    categoryId: docForm.categoryId,
    tagIds
  })
  message.success('保存成功')
  showDocForm.value = false
  await loadDocs()
}

async function removeDoc(row: DocInfo) {
  try {
    await docApi.remove(row.id)
    message.success('文档已删除')
    if (docs.value.length === 1 && pageNum.value > 1) {
      pageNum.value -= 1
    }
    await loadDocs()
  } catch {
    // 拦截器已提示
  }
}

/* ---------- 知识库删除 ---------- */
async function removeKb() {
  if (!kb.value) {
    return
  }
  await kbApi.remove(kb.value.id)
  message.success('知识库已删除')
  await router.replace('/')
}

onMounted(async () => {
  await loadKb()
  await Promise.all([loadCategories(), loadTags()])
  await loadDocs()
})

onUnmounted(stopPolling)
</script>

<template>
  <div class="shell page">
    <div class="hero">
      <div class="hero-main">
        <button class="back" type="button" @click="router.push('/')">← 知识库</button>
        <div class="hero-title">
          <h1>{{ kb?.name ?? '加载中…' }}</h1>
          <span v-if="kb" class="visibility" :class="kb.isPublic === 1 ? 'is-public' : 'is-private'">
            {{ kb.isPublic === 1 ? '公开' : '私有' }}
          </span>
        </div>
        <p class="hero-desc">{{ kb?.description || '暂无描述' }}</p>
      </div>
      <div v-if="canManage" class="hero-actions">
        <n-button size="small" @click="openCategoryCreate(0)">新建分类</n-button>
        <n-button size="small" type="primary" @click="openUpload">上传文档</n-button>
        <n-popconfirm @positive-click="removeKb">
          <template #trigger>
            <n-button size="small" type="error" quaternary>删除</n-button>
          </template>
          会级联删除所有分类与文档，确定？
        </n-popconfirm>
      </div>
    </div>

    <div class="body">
      <n-card class="side" :bordered="false" size="small">
        <div class="side-head">
          <n-text strong>分类</n-text>
          <n-button text size="tiny" @click="resetCategory">全部</n-button>
        </div>
        <n-tree
          v-if="treeData.length > 0"
          block-line
          default-expand-all
          :data="treeData"
          :selected-keys="selectedKeys"
          :render-suffix="renderSuffix"
          @update:selected-keys="selectCategory"
        />
        <n-empty v-else size="small" description="还没有分类" />
      </n-card>

      <n-card class="main" :bordered="false">
        <div class="toolbar">
          <n-input
            v-model:value="keyword"
            placeholder="搜索标题 / 内容"
            clearable
            style="width: 260px"
            @keyup.enter="pageNum = 1; loadDocs()"
          />
          <n-button @click="pageNum = 1; loadDocs()">搜索</n-button>
        </div>

        <n-data-table
          :columns="columns"
          :data="docs"
          :loading="loading"
          :pagination="pagination"
          :row-key="(row: DocInfo) => row.id"
          remote
        />
      </n-card>
    </div>

    <!-- 分类弹窗 -->
    <n-modal
      v-model:show="showCategoryForm"
      preset="card"
      :title="categoryEditingId === null ? '新建分类' : '编辑分类'"
      style="width: 420px"
    >
      <n-form ref="categoryFormRef" :model="categoryForm" :rules="categoryRules" label-placement="left" label-width="80">
        <n-form-item label="名称" path="name">
          <n-input v-model:value="categoryForm.name" placeholder="例如：安装指南" />
        </n-form-item>
        <n-form-item label="上级">
          <n-select v-model:value="categoryForm.parentId" :options="categoryOptions" />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showCategoryForm = false">取消</n-button>
          <n-button type="primary" @click="submitCategory">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 上传弹窗 -->
    <n-modal v-model:show="showUpload" preset="card" title="上传文档" style="width: 480px">
      <n-space vertical size="large">
        <n-upload
          :default-upload="false"
          :max="1"
          accept=".pdf,.doc,.docx,.md,.markdown"
          @change="handleFileChange"
        >
          <n-button>选择文件（PDF / Word / Markdown，≤50MB）</n-button>
        </n-upload>
        <n-form label-placement="left" label-width="80">
          <n-form-item label="分类">
            <n-select v-model:value="uploadForm.categoryId" :options="categoryOptions" clearable placeholder="可不选" />
          </n-form-item>
          <n-form-item label="标签">
            <n-input v-model:value="uploadForm.tags" placeholder="多个用英文逗号分隔，例如：安装,部署" />
          </n-form-item>
        </n-form>
      </n-space>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showUpload = false">取消</n-button>
          <n-button type="primary" :loading="uploadSubmitting" @click="submitUpload">上传</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 编辑文档弹窗 -->
    <n-modal v-model:show="showDocForm" preset="card" title="编辑文档" style="width: 480px">
      <n-form ref="docFormRef" :model="docForm" :rules="docRules" label-placement="left" label-width="80">
        <n-form-item label="标题" path="title">
          <n-input v-model:value="docForm.title" />
        </n-form-item>
        <n-form-item label="分类">
          <n-select v-model:value="docForm.categoryId" :options="categoryOptions" clearable placeholder="可不选" />
        </n-form-item>
        <n-form-item label="标签">
          <n-select
            v-model:value="docForm.tagNames"
            multiple
            filterable
            tag
            :options="tagOptions"
            placeholder="选择或输入标签后回车"
          />
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showDocForm = false">取消</n-button>
          <n-button type="primary" @click="submitDocEdit">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.hero {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  padding: 20px 22px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-xs);
}

.back {
  border: none;
  background: none;
  padding: 0;
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
}

.back:hover {
  color: var(--ink);
}

.hero-title {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 8px 0 6px;
}

.hero-title h1 {
  margin: 0;
  font-size: 22px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.visibility {
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 999px;
}

.visibility.is-public {
  background: #ecfdf3;
  color: #067647;
}

.visibility.is-private {
  background: #fff6ed;
  color: #b54708;
}

.hero-desc {
  margin: 0;
  max-width: 720px;
  color: var(--muted);
  font-size: 13px;
}

.hero-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.body {
  display: flex;
  gap: 16px;
  align-items: flex-start;
}

.side {
  width: 248px;
  flex-shrink: 0;
  border-radius: 14px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-xs);
}

.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.main {
  flex: 1;
  min-width: 0;
  border-radius: 14px;
  background: var(--surface);
  border: 1px solid var(--border);
  box-shadow: var(--shadow-xs);
}

.toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
}

@media (max-width: 900px) {
  .body {
    flex-direction: column;
  }

  .side {
    width: 100%;
  }
}
</style>
