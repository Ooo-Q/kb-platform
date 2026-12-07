<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { NButton, NCard, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSpace, NSwitch, NTag } from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui'
import { useRouter } from 'vue-router'
import { kbApi } from '@/api/kb'
import type { KbInfo, KbSavePayload } from '@/api/kb'
import { message } from '@/utils/feedback'

const router = useRouter()
const loading = ref(false)
const rows = ref<KbInfo[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const keyword = ref('')

const showForm = ref(false)
const editingId = ref<number | null>(null)
const submitting = ref(false)
const formRef = ref<FormInst | null>(null)
const formData = reactive({ name: '', description: '', isPublic: 1 })

const rules: FormRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }]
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

const columns = computed<DataTableColumns<KbInfo>>(() => [
  { title: 'ID', key: 'id', width: 70 },
  { title: '名称', key: 'name', width: 180 },
  { title: '描述', key: 'description', render: (row) => row.description || '—' },
  { title: '创建者', key: 'ownerName', width: 120, render: (row) => row.ownerName || '—' },
  {
    title: '可见性',
    key: 'isPublic',
    width: 90,
    render: (row) =>
      h(NTag, { size: 'small', bordered: false, type: row.isPublic === 1 ? 'success' : 'warning' },
        { default: () => (row.isPublic === 1 ? '公开' : '私有') })
  },
  { title: '文档数', key: 'docCount', width: 90 },
  { title: '创建时间', key: 'createTime', width: 170 },
  {
    title: '操作',
    key: 'actions',
    width: 170,
    render: (row) =>
      h(NSpace, { size: 4 }, () => [
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => router.push('/kb/' + row.id) }, { default: () => '查看' }),
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => openEdit(row) }, { default: () => '编辑' }),
        h(NPopconfirm, { onPositiveClick: () => void handleDelete(row) }, {
          trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
          default: () => '删除该知识库？其分类与文档会一起删除'
        })
      ])
  }
])

async function load() {
  loading.value = true
  try {
    const result = await kbApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value.trim() || undefined
    })
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  formData.name = ''
  formData.description = ''
  formData.isPublic = 1
  showForm.value = true
}

function openEdit(row: KbInfo) {
  editingId.value = row.id
  formData.name = row.name
  formData.description = row.description ?? ''
  formData.isPublic = row.isPublic
  showForm.value = true
}

async function submit() {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    const payload: KbSavePayload = {
      name: formData.name.trim(),
      description: formData.description.trim() || undefined,
      isPublic: formData.isPublic
    }
    if (editingId.value === null) {
      await kbApi.create(payload)
      message.success('创建成功')
    } else {
      await kbApi.update(editingId.value, payload)
      message.success('保存成功')
    }
    showForm.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: KbInfo) {
  try {
    await kbApi.remove(row.id)
    message.success('删除成功')
    if (rows.value.length === 1 && pageNum.value > 1) {
      pageNum.value -= 1
    }
    await load()
  } catch {
    // 拦截器已提示
  }
}

onMounted(load)
</script>

<template>
  <n-card :bordered="false" class="page-card">
    <div class="toolbar">
      <n-space>
        <n-input
          v-model:value="keyword"
          placeholder="搜索知识库名称"
          clearable
          style="width: 220px"
          @keyup.enter="pageNum = 1; load()"
        />
        <n-button @click="pageNum = 1; load()">搜索</n-button>
      </n-space>
      <n-button type="primary" @click="openCreate">新建知识库</n-button>
    </div>

    <n-data-table
      :columns="columns"
      :data="rows"
      :loading="loading"
      :pagination="pagination"
      :row-key="(row: KbInfo) => row.id"
      remote
    />
  </n-card>

  <n-modal v-model:show="showForm" preset="card" :title="editingId === null ? '新建知识库' : '编辑知识库'" style="width: 480px">
    <n-form ref="formRef" :model="formData" :rules="rules" label-placement="left" label-width="80">
      <n-form-item label="名称" path="name">
        <n-input v-model:value="formData.name" placeholder="例如：产品手册库" />
      </n-form-item>
      <n-form-item label="描述">
        <n-input v-model:value="formData.description" type="textarea" :autosize="{ minRows: 2, maxRows: 4 }" placeholder="可空" />
      </n-form-item>
      <n-form-item label="公开">
        <n-switch v-model:value="formData.isPublic" :checked-value="1" :unchecked-value="0">
          <template #checked>公开</template>
          <template #unchecked>私有</template>
        </n-switch>
      </n-form-item>
    </n-form>
    <template #footer>
      <n-space justify="end">
        <n-button @click="showForm = false">取消</n-button>
        <n-button type="primary" :loading="submitting" @click="submit">保存</n-button>
      </n-space>
    </template>
  </n-modal>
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
</style>
