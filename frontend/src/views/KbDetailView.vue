<script setup lang="ts">
import { computed, h, onMounted, onUnmounted, reactive, ref } from 'vue'
import {
  NButton,
  NDataTable,
  NDropdown,
  NForm,
  NFormItem,
  NInput,
  NModal,
  NPopconfirm,
  NSelect,
  NSpace,
  NTag,
  NUpload
} from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules, SelectOption, UploadFileInfo } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { categoryApi, docApi, kbApi, tagApi } from '@/api/kb'
import type { CategoryNode, DocInfo, KbInfo, TagInfo } from '@/api/kb'
import AppIcon from '@/components/AppIcon.vue'
import ClampText from '@/components/ClampText.vue'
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
const pageSize = ref(20)
const keyword = ref('')
const selectedCategoryId = ref<number | null>(0)
const loading = ref(false)

/* 表格高度跟随内容区实际高度，保证卡片纵向撑满、分页贴底 */
const tableWrap = ref<HTMLElement | null>(null)
const tableHeight = ref(480)
let tableObserver: ResizeObserver | null = null

function syncTableHeight() {
  const el = tableWrap.value
  if (!el) {
    return
  }
  tableHeight.value = Math.max(240, el.clientHeight - 56)
}

const canManage = computed(() => {
  if (!kb.value) {
    return false
  }
  return userStore.isAdmin || kb.value.ownerId === userStore.user?.id
})

/** 分类树 → 下拉选项（带层级前缀） */
function flatten(nodes: CategoryNode[], depth = 0, out: { label: string; value: number }[] = []) {
  for (const node of nodes) {
    out.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    flatten(node.children, depth + 1, out)
  }
  return out
}

const categoryOptions = computed<SelectOption[]>(() => flatten(categories.value))

/** 仅“分类管理 → 上级分类”需要顶级选项 */
const parentCategoryOptions = computed<SelectOption[]>(() => [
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
    width: 200,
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
    width: 120,
    render: (row) => (row.categoryId ? categoryNameMap.value.get(row.categoryId) ?? '—' : '—')
  },
  { title: '类型', key: 'fileType', width: 80 },
  {
    title: '标签',
    key: 'tags',
    width: 150,
    render: (row) =>
      row.tags.length === 0
        ? '—'
        : h(NSpace, { size: 4 }, () => row.tags.map((tag) => h(NTag, { size: 'small', bordered: false }, { default: () => tag })))
  },
  { title: '大小', key: 'fileSize', width: 90, render: (row) => formatSize(row.fileSize) },
  {
    title: '状态',
    key: 'status',
    width: 90,
    render: (row) => {
      const info = statusMap[row.status] ?? { text: '未知', type: 'default' as const }
      return h(NTag, { size: 'small', type: info.type, bordered: false }, { default: () => info.text })
    }
  },
  { title: '上传时间', key: 'createTime', width: 170 },
  {
    title: '操作',
    key: 'actions',
    width: 100,
    render: (row) =>
      canManage.value
        ? h(NSpace, { size: 4 }, () => [
            h(NButton, { size: 'tiny', text: true, onClick: () => openDocEdit(row) }, { default: () => '编辑' }),
            h(
              NPopconfirm,
              { onPositiveClick: () => void removeDoc(row) },
              {
                trigger: () => h(NButton, { size: 'tiny', type: 'error', text: true }, { default: () => '删除' }),
                default: () => '确定删除该文档？原文件也会删除'
              }
            )
          ])
        : h(NButton, { size: 'tiny', text: true, onClick: () => router.push(`/doc/${row.id}`) }, { default: () => '查看' })
  }
])

const pagination = computed(() => ({
  page: pageNum.value,
  pageSize: pageSize.value,
  itemCount: total.value,
  showSizePicker: true,
  pageSizes: [10, 20, 50, 100],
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

async function loadDocs() {
  loading.value = true
  try {
    const result = await docApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      kbId,
      categoryId: selectedCategoryId.value && selectedCategoryId.value > 0 ? selectedCategoryId.value : undefined,
      keyword: keyword.value.trim() || undefined
    })
    docs.value = result.list
    total.value = result.total
    syncPolling()
  } finally {
    loading.value = false
  }
}

const categoryFilterOptions = computed<SelectOption[]>(() => [
  { label: '全部分类', value: 0 },
  ...flatten(categories.value)
])

function onCategoryChange(value: number | null) {
  selectedCategoryId.value = value && value > 0 ? value : value === 0 ? 0 : null
  pageNum.value = 1
  void loadDocs()
}

function selectedCategoryNode(): CategoryNode | null {
  return selectedCategoryId.value ? findNode(categories.value, selectedCategoryId.value) : null
}

function renameSelectedCategory() {
  const node = selectedCategoryNode()
  if (node) {
    openCategoryEdit(node)
  }
}

const showCategoryDelete = ref(false)
const pendingCategoryDelete = ref<CategoryNode | null>(null)

const categoryMenu = computed(() => [
  { label: '新建分类', key: 'create' },
  { label: '重命名当前分类', key: 'rename', disabled: !selectedCategoryId.value },
  { label: '删除当前分类', key: 'delete', disabled: !selectedCategoryId.value }
])

function onCategoryMenu(key: string) {
  if (key === 'create') {
    openCategoryCreate(0)
  } else if (key === 'rename') {
    renameSelectedCategory()
  } else if (key === 'delete') {
    const node = selectedCategoryNode()
    if (node) {
      pendingCategoryDelete.value = node
      showCategoryDelete.value = true
    }
  }
}

async function confirmCategoryDelete() {
  const node = pendingCategoryDelete.value
  pendingCategoryDelete.value = null
  showCategoryDelete.value = false
  if (node) {
    await removeCategory(node)
  }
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
const uploadForm = reactive({ title: '', categoryId: null as number | null, tags: '' })
const uploadSubmitting = ref(false)

function openUpload() {
  uploadFile.value = null
  uploadForm.title = ''
  uploadForm.categoryId = selectedCategoryId.value
  uploadForm.tags = ''
  showUpload.value = true
}

function handleFileChange(data: { fileList: UploadFileInfo[] }) {
  const file = data.fileList[0]?.file ?? null
  uploadFile.value = file
  if (!uploadForm.title && file) {
    uploadForm.title = file.name.replace(/\.[^.]+$/, '')
  }
}

async function submitUpload() {
  if (!uploadFile.value) {
    message.warning('请选择要上传的文件')
    return
  }
  uploadSubmitting.value = true
  try {
    await docApi.upload(
      uploadFile.value,
      kbId,
      uploadForm.categoryId,
      uploadForm.tags.trim() || undefined,
      uploadForm.title.trim() || undefined
    )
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
function goBack() {
  if (window.history.state && window.history.state.back) {
    router.back()
  } else {
    void router.push('/')
  }
}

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
  if (tableWrap.value && typeof ResizeObserver !== 'undefined') {
    tableObserver = new ResizeObserver(syncTableHeight)
    tableObserver.observe(tableWrap.value)
    syncTableHeight()
  }
})

onUnmounted(() => {
  stopPolling()
  tableObserver?.disconnect()
})
</script>

<template>
  <div class="page">
    <header class="kb-head">
      <div class="kb-head-left">
        <div class="kb-title-row">
          <button type="button" class="back-btn" aria-label="返回上一页" @click="goBack">
            <AppIcon name="arrow-left" :size="15" />
            <span class="back-text">返回</span>
          </button>
          <h1 class="kb-title">{{ kb?.name ?? '加载中…' }}</h1>
          <span v-if="kb" class="visibility" :class="kb.isPublic === 1 ? 'is-public' : 'is-private'">
            {{ kb.isPublic === 1 ? '公开' : '私有' }}
          </span>
          <span class="kb-count">{{ total }} 篇文档</span>
        </div>

        <div v-if="kb?.description" class="kb-desc">
          <ClampText :text="kb.description" :lines="1" />
        </div>
        <p v-else class="kb-desc is-empty">暂无描述</p>
      </div>

      <div class="kb-head-right">
        <div class="kb-toolbar">
          <n-input
            v-model:value="keyword"
            placeholder="搜索标题 / 内容"
            clearable
            style="width: 160px"
            @keyup.enter="pageNum = 1; loadDocs()"
          />
          <n-button @click="pageNum = 1; loadDocs()">搜索</n-button>
          <n-select
            v-model:value="selectedCategoryId"
            :options="categoryFilterOptions"
            placeholder="全部分类"
            clearable
            style="width: 120px"
            @update:value="onCategoryChange"
          />
          <n-dropdown v-if="canManage" trigger="click" :options="categoryMenu" @select="onCategoryMenu">
            <n-button size="small" quaternary>分类管理</n-button>
          </n-dropdown>
        </div>

        <div class="kb-actions">
          <template v-if="canManage">
            <n-popconfirm @positive-click="removeKb">
              <template #trigger>
                <n-button size="small" type="error" quaternary>删除</n-button>
              </template>
              会级联删除所有分类与文档，确定？
            </n-popconfirm>
            <n-button size="small" type="primary" @click="openUpload">上传文档</n-button>
          </template>
        </div>
      </div>
    </header>

    <div class="body">
      <section class="doc-card">
        <div ref="tableWrap" class="doc-table">
          <n-data-table
            :max-height="tableHeight"
            :scroll-x="1000"
            :columns="columns"
            :data="docs"
            :loading="loading"
            :pagination="pagination"
            :row-key="(row: DocInfo) => row.id"
            :row-props="rowProps"
            remote
          />
        </div>
      </section>
    </div>

    <!-- 删除分类确认 -->
    <n-modal v-model:show="showCategoryDelete" preset="card" title="删除分类" style="width: 380px">
      <p class="confirm-text">确定删除分类「{{ pendingCategoryDelete?.name ?? '' }}」？其下文档会变为未分类。</p>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showCategoryDelete = false">取消</n-button>
          <n-button type="error" @click="confirmCategoryDelete">删除</n-button>
        </n-space>
      </template>
    </n-modal>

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
          <n-select v-model:value="categoryForm.parentId" :options="parentCategoryOptions" />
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
          <n-form-item label="标题">
            <n-input v-model:value="uploadForm.title" maxlength="200" placeholder="留空则用文件名作为标题" />
          </n-form-item>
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
  gap: 12px;
}

/* 描述最多两行，避免长描述把页面撑乱 */
.page :deep(.subtitle) {
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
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

.body {
  display: grid;
  grid-template-columns: 260px minmax(0, 1fr);
  gap: 16px;
  align-items: stretch;
}

.side-card,
.doc-card {
  display: flex;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: var(--surface);
  box-shadow: var(--shadow-xs);
}

.side-head {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: space-between;
  padding: 14px 16px 8px;
}

.side-title {
  font-size: 14px;
  font-weight: 650;
  color: var(--ink);
}

.side-count {
  font-size: 12px;
  color: var(--muted-2);
}

.side-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px 8px 12px;
}

.side-foot {
  flex: none;
  padding: 8px 12px;
  border-top: 1px solid var(--border);
}

.side-item {
  display: block;
  width: 100%;
  padding: 8px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--muted);
  font-size: 13.5px;
  text-align: left;
  cursor: pointer;
}

.side-item:hover {
  background: #f6f7f8;
  color: var(--ink);
}

.side-item.active {
  background: #f2f3f5;
  color: var(--ink);
  font-weight: 600;
}

.doc-toolbar {
  display: flex;
  flex: none;
  align-items: center;
  gap: 8px;
  padding: 12px 16px;
  border-bottom: 1px solid var(--border);
}

.doc-count {
  margin-left: auto;
  color: var(--muted-2);
  font-size: 12.5px;
}

.doc-table {
  flex: 1;
  min-height: 0;
  padding: 4px 12px 8px;
}

@media (max-width: 900px) {
  .body {
    grid-template-columns: 1fr;
  }
}

/* ---------- v2：纵向铺满布局 ---------- */
.page {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  gap: 12px;
  padding-top: 4px;
  overflow: hidden;
}

.kb-head {
  display: flex;
  flex: none;
  flex-direction: column;
  gap: 8px;
}

.kb-crumb {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12.5px;
  color: var(--muted-2);
}

.kb-crumb a {
  color: var(--muted-2);
  text-decoration: none;
}

.kb-crumb a:hover {
  color: var(--ink);
}

.crumb-sep {
  color: var(--muted-2);
}

.kb-title-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.back-chip {
  height: 26px;
  padding: 0 10px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
}

.back-chip:hover {
  border-color: #d8dade;
  color: var(--ink);
}

.kb-title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  color: var(--ink);
}

.kb-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-left: auto;
}

.kb-desc {
  max-width: 100%;
  margin: 0;
  font-size: 13px;
  color: var(--muted);
}

.kb-desc.is-empty {
  color: var(--muted-2);
}

.body {
  flex: 1;
  min-height: 0;
  align-items: stretch;
}

.side-card,
.doc-card {
  height: 100%;
}

.doc-table {
  flex: 1;
  min-height: 0;
  padding: 0 12px 8px;
  overflow: hidden;
}

@media (max-width: 900px) {
  .page {
    overflow: auto;
  }
}

/* 分类降级为下拉：单列铺满 */
.body {
  display: flex;
  flex-direction: column;
}

.doc-card {
  flex: 1;
  min-height: 0;
}

.doc-toolbar {
  flex-wrap: wrap;
}

/* 返回：有边框的明确按钮，点击区域更大 */
.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 32px;
  padding: 0 12px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--surface);
  color: var(--ink-2);
  font-size: 13px;
  cursor: pointer;
  transition: background 0.15s ease, border-color 0.15s ease, color 0.15s ease;
}

.back-btn:hover {
  border-color: #d8dade;
  background: #f7f8f9;
  color: var(--ink);
}

.back-arrow {
  display: inline-block;
  font-size: 14px;
  line-height: 1;
  transition: transform 0.15s ease;
}

.back-btn:hover .back-arrow {
  transform: translateX(-2px);
}

.back-btn:active {
  background: #eceef1;
}

/* 描述：默认一行，可展开 */
.kb-desc-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.kb-desc-row .kb-desc {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  flex: 1;
  min-width: 0;
}

.kb-desc-row.expanded .kb-desc {
  -webkit-line-clamp: 4;
  max-height: 96px;
  overflow-y: auto;
}

.desc-toggle {
  flex: none;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--accent);
  font-size: 12.5px;
  line-height: 20px;
  cursor: pointer;
}

.desc-toggle:hover {
  text-decoration: underline;
}

/* ---------- 最终覆盖（去重） ---------- */
.kb-title-row {
  flex-wrap: wrap;
}

.kb-head {
  display: flex;
  flex: none;
  flex-direction: row;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.kb-head-left {
  display: flex;
  min-width: 0;
  flex-direction: column;
  gap: 6px;
}

.kb-head-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  transform: translateY(4px);
}

.kb-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-left: 0;
  padding: 0;
}

.kb-actions {
  margin-left: 0;
}

.kb-desc {
  max-width: 420px;
}

.kb-count {
  color: var(--muted-2);
  font-size: 12.5px;
}

.doc-card {
  flex: 1;
  min-height: 0;
}

.doc-table {
  padding: 20px 22px;
}

/* 与 AI 问答一致：顶栏→白卡 = 22 + 58.8 + 22 */
.page {
  gap: 16px;
  margin-top: -4px;
  padding-top: 0;
}

/* 分页贴底居中 */
.doc-table .n-data-table {
  display: flex;
  height: 100%;
  padding-top: 6px;
  flex-direction: column;
  overflow: hidden;
}

.doc-table .n-data-table__pagination {
  margin-top: auto;
  flex: none;
  padding: 12px 16px;
}

.confirm-text {
  margin: 0 0 4px;
  color: var(--muted);
  font-size: 13.5px;
  line-height: 1.7;
}

/* 返回按钮与文档详情一致：图标 + 文字 */
.back-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px 0 8px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
  transition: color 0.15s ease, border-color 0.15s ease, background 0.15s ease;
}

.back-btn:hover {
  border-color: var(--border-strong);
  background: var(--surface-2);
  color: var(--ink);
}
</style>