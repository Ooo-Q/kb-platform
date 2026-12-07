<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import { NButton, NCard, NDataTable, NForm, NFormItem, NInput, NModal, NPopconfirm, NSpace, NTag } from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules } from 'naive-ui'
import { adminRoleApi } from '@/api/admin'
import type { AdminRole } from '@/api/admin'
import { message } from '@/utils/feedback'

const loading = ref(false)
const rows = ref<AdminRole[]>([])

const showForm = ref(false)
const editingId = ref<number | null>(null)
const submitting = ref(false)
const formRef = ref<FormInst | null>(null)
const formData = reactive({ roleCode: '', roleName: '' })

const rules: FormRules = {
  roleCode: [{ required: true, message: '请输入角色编码', trigger: 'blur' }],
  roleName: [{ required: true, message: '请输入角色名称', trigger: 'blur' }]
}

function isBuiltIn(code: string) {
  return code === 'ADMIN' || code === 'USER'
}

const columns = computed<DataTableColumns<AdminRole>>(() => [
  { title: 'ID', key: 'id', width: 80 },
  {
    title: '角色编码',
    key: 'roleCode',
    width: 160,
    render: (row) =>
      h(
        NTag,
        { size: 'small', bordered: false, type: isBuiltIn(row.roleCode) ? 'warning' : 'default' },
        { default: () => row.roleCode }
      )
  },
  { title: '角色名称', key: 'roleName' },
  { title: '创建时间', key: 'createTime', width: 170 },
  {
    title: '操作',
    key: 'actions',
    width: 160,
    render: (row) =>
      h(NSpace, { size: 4 }, () => [
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => openEdit(row) }, { default: () => '编辑' }),
        isBuiltIn(row.roleCode)
          ? h(NTag, { size: 'small', bordered: false }, { default: () => '内置' })
          : h(
              NPopconfirm,
              { onPositiveClick: () => void handleDelete(row) },
              {
                trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
                default: () => '确定删除该角色？'
              }
            )
      ])
  }
])

async function load() {
  loading.value = true
  try {
    rows.value = await adminRoleApi.list()
  } finally {
    loading.value = false
  }
}

function openCreate() {
  editingId.value = null
  formData.roleCode = ''
  formData.roleName = ''
  showForm.value = true
}

function openEdit(row: AdminRole) {
  editingId.value = row.id
  formData.roleCode = row.roleCode
  formData.roleName = row.roleName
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
    if (editingId.value === null) {
      await adminRoleApi.create({ roleCode: formData.roleCode.trim(), roleName: formData.roleName.trim() })
      message.success('新增成功')
    } else {
      await adminRoleApi.update(editingId.value, {
        roleCode: formData.roleCode.trim(),
        roleName: formData.roleName.trim()
      })
      message.success('保存成功')
    }
    showForm.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function handleDelete(row: AdminRole) {
  try {
    await adminRoleApi.remove(row.id)
    message.success('删除成功')
    await load()
  } catch {
    // 拦截器已提示（例如"该角色下还有用户，不能删除"）
  }
}

onMounted(load)
</script>

<template>
  <n-card :bordered="false" class="page-card">
    <div class="toolbar">
      <span class="title">角色列表</span>
      <n-button type="primary" @click="openCreate">新增角色</n-button>
    </div>

    <n-data-table :columns="columns" :data="rows" :loading="loading" :row-key="(row: AdminRole) => row.id" />
  </n-card>

  <n-modal
    v-model:show="showForm"
    preset="card"
    :title="editingId === null ? '新增角色' : '编辑角色'"
    style="width: 460px"
  >
    <n-form ref="formRef" :model="formData" :rules="rules" label-placement="left" label-width="80">
      <n-form-item label="角色编码" path="roleCode">
        <n-input
          v-model:value="formData.roleCode"
          :disabled="editingId !== null && isBuiltIn(formData.roleCode)"
          placeholder="如 EDITOR，保存时自动转大写"
        />
      </n-form-item>
      <n-form-item label="角色名称" path="roleName">
        <n-input v-model:value="formData.roleName" placeholder="如 编辑" />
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

.title {
  font-weight: 600;
}
</style>
