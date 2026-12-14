<script setup lang="ts">
import { computed, h, onMounted, reactive, ref } from 'vue'
import {
  NButton,
  NCard,
  NDataTable,
  NForm,
  NFormItem,
  NInput,
  NModal,
  NPopconfirm,
  NSelect,
  NSpace,
  NSwitch,
  NTag
} from 'naive-ui'
import type { DataTableColumns, FormInst, FormRules, SelectOption } from 'naive-ui'
import { adminRoleApi, adminUserApi } from '@/api/admin'
import type { AdminRole, AdminUser, UserCreatePayload, UserUpdatePayload } from '@/api/admin'
import PageHeader from '@/components/PageHeader.vue'
import { useTableMaxHeight } from '@/composables/useTableMaxHeight'
import { message } from '@/utils/feedback'

const loading = ref(false)
const rows = ref<AdminUser[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(20)
const tableMaxHeight = useTableMaxHeight()
const keyword = ref('')

const roles = ref<AdminRole[]>([])
const roleOptions = computed<SelectOption[]>(() =>
  roles.value.map((role) => ({ label: `${role.roleName}（${role.roleCode}）`, value: role.id }))
)

const showForm = ref(false)
const editingId = ref<number | null>(null)
const submitting = ref(false)
const formRef = ref<FormInst | null>(null)
const formData = reactive({
  username: '',
  password: '',
  nickname: '',
  email: '',
  status: 1 as number,
  roleIds: [] as number[]
})

const formRules = computed<FormRules>(() => {
  const passwordRules =
    editingId.value === null
      ? [
          { required: true, message: '请输入密码', trigger: 'blur' as const },
          { min: 6, max: 32, message: '密码长度 6-32 位', trigger: 'blur' as const }
        ]
      : [
          {
            validator: (_rule: unknown, value: string) => !value || (value.length >= 6 && value.length <= 32),
            message: '密码长度 6-32 位',
            trigger: 'blur' as const
          }
        ]
  return {
    username: [
      { required: true, message: '请输入用户名', trigger: 'blur' as const },
      { min: 3, max: 20, message: '用户名长度 3-20 位', trigger: 'blur' as const },
      {
        pattern: /^[A-Za-z0-9_]+$/,
        message: '只能包含字母、数字、下划线',
        trigger: 'blur' as const
      }
    ],
    password: passwordRules,
    nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' as const }]
  }
})

const showRoles = ref(false)
const roleTarget = ref<AdminUser | null>(null)
const selectedRoleIds = ref<number[]>([])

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

const columns = computed<DataTableColumns<AdminUser>>(() => [
  { title: '用户名', key: 'username', width: 140 },
  { title: '昵称', key: 'nickname', width: 140 },
  {
    title: '邮箱',
    key: 'email',
    render: (row) => row.email || '—'
  },
  {
    title: '角色',
    key: 'roles',
    render: (row) =>
      row.roles.length === 0
        ? '—'
        : h(
            NSpace,
            { size: 4 },
            () =>
              row.roles.map((role) =>
                h(
                  NTag,
                  { size: 'small', bordered: false, type: role === 'ADMIN' ? 'error' : 'default' },
                  { default: () => role }
                )
              )
          )
  },
  {
    title: '状态',
    key: 'status',
    width: 90,
    render: (row) =>
      h(NSwitch, {
        value: row.status === 1,
        size: 'small',
        onUpdateValue: (value: boolean) => {
          void toggleStatus(row, value)
        }
      })
  },
  { title: '创建时间', key: 'createTime', width: 170 },
  {
    title: () => h('span', { class: 'action-title' }, '操作'),
    key: 'actions',
    width: 230,
    render: (row) =>
      h(NSpace, { size: 4, class: 'action-group' }, () => [
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => openEdit(row) }, { default: () => '编辑' }),
        h(NButton, { size: 'tiny', quaternary: true, onClick: () => openRoles(row) }, { default: () => '分配角色' }),
        h(
          NPopconfirm,
          { onPositiveClick: () => void handleDelete(row) },
          {
            trigger: () => h(NButton, { size: 'tiny', type: 'error', quaternary: true }, { default: () => '删除' }),
            default: () => '确定删除该用户？'
          }
        )
      ])
  }
])

async function load() {
  loading.value = true
  try {
    const result = await adminUserApi.list({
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

async function loadRoles() {
  roles.value = await adminRoleApi.list()
}

function handleSearch() {
  pageNum.value = 1
  void load()
}

function roleIdsOf(user: AdminUser): number[] {
  return user.roles
    .map((code) => roles.value.find((role) => role.roleCode === code)?.id)
    .filter((id): id is number => typeof id === 'number')
}

function resetForm() {
  formData.username = ''
  formData.password = ''
  formData.nickname = ''
  formData.email = ''
  formData.status = 1
  formData.roleIds = []
}

function openCreate() {
  editingId.value = null
  resetForm()
  showForm.value = true
}

function openEdit(row: AdminUser) {
  editingId.value = row.id
  formData.username = row.username
  formData.password = ''
  formData.nickname = row.nickname
  formData.email = row.email ?? ''
  formData.status = row.status
  formData.roleIds = roleIdsOf(row)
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
      const payload: UserCreatePayload = {
        username: formData.username.trim(),
        password: formData.password,
        nickname: formData.nickname.trim(),
        email: formData.email.trim() || undefined,
        status: formData.status,
        roleIds: formData.roleIds.length > 0 ? formData.roleIds : undefined
      }
      await adminUserApi.create(payload)
      message.success('新增成功')
    } else {
      const payload: UserUpdatePayload = {
        username: formData.username.trim(),
        password: formData.password || undefined,
        nickname: formData.nickname.trim(),
        email: formData.email.trim() || undefined,
        status: formData.status,
        roleIds: formData.roleIds.length > 0 ? formData.roleIds : undefined
      }
      await adminUserApi.update(editingId.value, payload)
      message.success('保存成功')
    }
    showForm.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

function openRoles(row: AdminUser) {
  roleTarget.value = row
  selectedRoleIds.value = roleIdsOf(row)
  showRoles.value = true
}

async function submitRoles() {
  if (!roleTarget.value) {
    return
  }
  if (selectedRoleIds.value.length === 0) {
    message.warning('至少选择一个角色')
    return
  }
  submitting.value = true
  try {
    await adminUserApi.assignRoles(roleTarget.value.id, selectedRoleIds.value)
    message.success('角色已更新')
    showRoles.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

async function toggleStatus(row: AdminUser, enabled: boolean) {
  try {
    await adminUserApi.updateStatus(row.id, enabled ? 1 : 0)
    row.status = enabled ? 1 : 0
    message.success(enabled ? '已启用' : '已禁用')
  } catch {
    // 失败时重新拉取，保证开关状态与服务端一致
    await load()
  }
}

async function handleDelete(row: AdminUser) {
  try {
    await adminUserApi.remove(row.id)
    message.success('删除成功')
    if (rows.value.length === 1 && pageNum.value > 1) {
      pageNum.value -= 1
    }
    await load()
  } catch {
    // 错误提示已由 axios 拦截器统一弹出
  }
}

onMounted(async () => {
  await loadRoles()
  await load()
})
</script>

<template>
  <div class="page list-page">
    <PageHeader title="用户管理">
      <template #actions>
        <n-input
          v-model:value="keyword"
          placeholder="搜索用户名 / 昵称"
          clearable
          style="width: 200px"
          @keyup.enter="handleSearch"
        />
        <n-button @click="handleSearch">搜索</n-button>
        <n-button type="primary" @click="openCreate">新增用户</n-button>
      </template>
    </PageHeader>
    <n-card :bordered="false" class="page-card list-card">

    <n-data-table :max-height="tableMaxHeight" :scroll-x="880"
      :columns="columns"
      :data="rows"
      :loading="loading"
      :pagination="pagination"
      :row-key="(row: AdminUser) => row.id"
      remote
    />
  </n-card>

  <n-modal
    v-model:show="showForm"
    preset="card"
    :title="editingId === null ? '新增用户' : '编辑用户'"
    style="width: 520px"
  >
    <n-form ref="formRef" :model="formData" :rules="formRules" label-placement="left" label-width="80">
      <n-form-item label="用户名" path="username">
        <n-input v-model:value="formData.username" maxlength="20" placeholder="3-20 位字母、数字或下划线" />
      </n-form-item>
      <n-form-item label="密码" path="password">
        <n-input
          v-model:value="formData.password"
          type="password"
          show-password-on="click"
          :placeholder="editingId === null ? '至少 6 位' : '留空表示不修改'"
        />
      </n-form-item>
      <n-form-item label="昵称" path="nickname">
        <n-input v-model:value="formData.nickname" placeholder="请输入昵称" />
      </n-form-item>
      <n-form-item label="邮箱" path="email">
        <n-input v-model:value="formData.email" placeholder="可空" />
      </n-form-item>
      <n-form-item label="角色" path="roleIds">
        <n-select v-model:value="formData.roleIds" multiple :options="roleOptions" placeholder="不选默认 USER" />
      </n-form-item>
      <n-form-item label="状态">
        <n-switch v-model:value="formData.status" :checked-value="1" :unchecked-value="0">
          <template #checked>正常</template>
          <template #unchecked>禁用</template>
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

  <n-modal
    v-model:show="showRoles"
    preset="card"
    :title="`分配角色 · ${roleTarget?.username ?? ''}`"
    style="width: 440px"
  >
    <n-select v-model:value="selectedRoleIds" multiple :options="roleOptions" placeholder="选择角色" />
    <template #footer>
      <n-space justify="end">
        <n-button @click="showRoles = false">取消</n-button>
        <n-button type="primary" :loading="submitting" @click="submitRoles">保存</n-button>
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