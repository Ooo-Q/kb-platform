<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { NButton, NForm, NFormItem, NInput, NModal, NPopconfirm, NScrollbar, NSelect, NSpace, NSwitch, NTag } from 'naive-ui'
import type { FormInst, FormRules, SelectOption } from 'naive-ui'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { authApi } from '@/api/auth'
import { categoryApi, docApi, kbApi, tagApi } from '@/api/kb'
import type { CategoryNode, DocInfo, KbInfo, TagInfo } from '@/api/kb'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const router = useRouter()
const userStore = useUserStore()

const profile = reactive({ username: '', nickname: '', email: '' })
const savingProfile = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const savingPwd = ref(false)

const myKbs = ref<KbInfo[]>([])
const myDocs = ref<DocInfo[]>([])

/* ---------- 编辑 / 删除知识库 ---------- */
const showKbForm = ref(false)
const kbEditingId = ref<number | null>(null)
const kbFormRef = ref<FormInst | null>(null)
const kbSubmitting = ref(false)
const kbForm = reactive({ name: '', description: '', isPublic: 1 })
const kbRules: FormRules = {
  name: [{ required: true, message: '请输入名称', trigger: 'blur' }]
}

function openKbEdit(kb: KbInfo) {
  kbEditingId.value = kb.id
  kbForm.name = kb.name
  kbForm.description = kb.description ?? ''
  kbForm.isPublic = kb.isPublic
  showKbForm.value = true
}

async function submitKbEdit() {
  if (!kbFormRef.value || kbEditingId.value === null) {
    return
  }
  try {
    await kbFormRef.value.validate()
  } catch {
    return
  }
  kbSubmitting.value = true
  try {
    await kbApi.update(kbEditingId.value, {
      name: kbForm.name.trim(),
      description: kbForm.description.trim() || undefined,
      isPublic: kbForm.isPublic
    })
    message.success('保存成功')
    showKbForm.value = false
    await loadLists()
  } finally {
    kbSubmitting.value = false
  }
}

async function removeKb(kb: KbInfo) {
  try {
    await kbApi.remove(kb.id)
    message.success('知识库已删除')
    await loadLists()
  } catch {
    // 拦截器已提示
  }
}

/* ---------- 编辑 / 删除文档 ---------- */
const showDocForm = ref(false)
const docEditingId = ref<number | null>(null)
const docFormRef = ref<FormInst | null>(null)
const docSubmitting = ref(false)
const docForm = reactive({ title: '', categoryId: null as number | null, tagNames: [] as string[] })
const docRules: FormRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }]
}
const docCategories = ref<CategoryNode[]>([])
const allTags = ref<TagInfo[]>([])

function flattenCategories(nodes: CategoryNode[], depth = 0, out: { label: string; value: number }[] = []) {
  for (const node of nodes) {
    out.push({ label: `${'　'.repeat(depth)}${node.name}`, value: node.id })
    flattenCategories(node.children, depth + 1, out)
  }
  return out
}

const docCategoryOptions = computed<SelectOption[]>(() => flattenCategories(docCategories.value))
const tagOptions = computed<SelectOption[]>(() => allTags.value.map((tag) => ({ label: tag.name, value: tag.name })))

async function openDocEdit(doc: DocInfo) {
  try {
    const [tree, tags] = await Promise.all([categoryApi.tree(doc.kbId), tagApi.list()])
    docCategories.value = tree
    allTags.value = tags
  } catch {
    return
  }
  docEditingId.value = doc.id
  docForm.title = doc.title
  docForm.categoryId = doc.categoryId ?? null
  docForm.tagNames = [...doc.tags]
  showDocForm.value = true
}

async function resolveTagIds(names: string[]): Promise<number[]> {
  const ids: number[] = []
  for (const raw of names) {
    const name = raw.trim()
    if (!name) {
      continue
    }
    const existing = allTags.value.find((tag) => tag.name === name)
    if (existing) {
      ids.push(existing.id)
    } else {
      const created = await tagApi.create(name)
      allTags.value.push(created)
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
  docSubmitting.value = true
  try {
    const tagIds = await resolveTagIds(docForm.tagNames)
    await docApi.update(docEditingId.value, {
      title: docForm.title.trim(),
      categoryId: docForm.categoryId,
      tagIds
    })
    message.success('保存成功')
    showDocForm.value = false
    await loadLists()
  } finally {
    docSubmitting.value = false
  }
}

async function removeDoc(doc: DocInfo) {
  try {
    await docApi.remove(doc.id)
    message.success('文档已删除')
    await loadLists()
  } catch {
    // 拦截器已提示
  }
}

async function loadProfile() {
  const me = await authApi.me()
  userStore.setUser(me)
  profile.username = me.username || ''
  profile.nickname = me.nickname || ''
  profile.email = me.email || ''
}

async function loadLists() {
  const [kbs, docs] = await Promise.all([
    kbApi.list({ pageNum: 1, pageSize: 100, mine: true }),
    docApi.list({ pageNum: 1, pageSize: 100, mine: true })
  ])
  myKbs.value = kbs.list
  myDocs.value = docs.list
}

async function saveProfile() {
  const username = profile.username.trim()
  if (!/^[A-Za-z0-9_]{3,20}$/.test(username)) {
    message.warning('用户名需为 3-20 位字母、数字或下划线')
    return
  }
  if (!profile.nickname.trim()) {
    message.warning('昵称不能为空')
    return
  }
  savingProfile.value = true
  try {
    const user = await authApi.updateProfile({
      username,
      nickname: profile.nickname.trim(),
      email: profile.email.trim() || undefined
    })
    userStore.setUser(user)
    message.success('资料已保存')
  } finally {
    savingProfile.value = false
  }
}

async function changePassword() {
  if (!pwd.oldPassword || !pwd.newPassword) {
    message.warning('请填写原密码和新密码')
    return
  }
  if (pwd.newPassword.length < 6) {
    message.warning('新密码至少 6 位')
    return
  }
  if (pwd.newPassword !== pwd.confirm) {
    message.warning('两次输入的新密码不一致')
    return
  }
  savingPwd.value = true
  try {
    await authApi.changePassword({ oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    message.success('密码已修改')
    pwd.oldPassword = ''
    pwd.newPassword = ''
    pwd.confirm = ''
  } finally {
    savingPwd.value = false
  }
}

onMounted(async () => {
  await Promise.all([loadProfile(), loadLists()])
})
</script>

<template>
  <div class="profile-page">
    <PageHeader title="用户中心" />

    <div class="grid">
      <div class="col">
        <section class="p-card">
          <header class="p-head">账号信息</header>
          <div class="p-body">
            <n-scrollbar style="height: 100%">
              <n-form label-placement="left" label-width="72" :show-feedback="false">
                <n-form-item label="用户名">
                  <n-input v-model:value="profile.username" maxlength="20" placeholder="3-20 位字母、数字或下划线" />
                </n-form-item>
                <n-form-item label="昵称">
                  <n-input v-model:value="profile.nickname" maxlength="30" show-count placeholder="展示用昵称" />
                </n-form-item>
                <n-form-item label="邮箱">
                  <n-input v-model:value="profile.email" placeholder="可空" />
                </n-form-item>
                <n-form-item label="角色">
                  <div class="tags">
                    <n-tag v-for="role in userStore.user?.roles ?? []" :key="role" size="small" :bordered="false">
                      {{ role }}
                    </n-tag>
                  </div>
                </n-form-item>
              </n-form>
            </n-scrollbar>
          </div>
          <footer class="p-foot">
            <n-button type="primary" :loading="savingProfile" @click="saveProfile">保存资料</n-button>
          </footer>
        </section>

        <section class="p-card">
          <header class="p-head">修改密码</header>
          <div class="p-body">
            <n-scrollbar style="height: 100%">
              <n-form label-placement="left" label-width="72" :show-feedback="false">
                <n-form-item label="原密码">
                  <n-input v-model:value="pwd.oldPassword" type="password" show-password-on="click" placeholder="请输入原密码" />
                </n-form-item>
                <n-form-item label="新密码">
                  <n-input v-model:value="pwd.newPassword" type="password" show-password-on="click" placeholder="6-32 位" />
                </n-form-item>
                <n-form-item label="确认密码">
                  <n-input v-model:value="pwd.confirm" type="password" show-password-on="click" placeholder="再输一次" />
                </n-form-item>
              </n-form>
            </n-scrollbar>
          </div>
          <footer class="p-foot">
            <n-button :loading="savingPwd" @click="changePassword">修改密码</n-button>
          </footer>
        </section>
      </div>

      <div class="col">
        <section class="p-card">
          <header class="p-head">我的知识库</header>
          <div class="p-body">
            <n-scrollbar style="height: 100%">
              <div v-if="myKbs.length === 0" class="empty">还没有创建知识库</div>
              <div
                v-for="kb in myKbs"
                :key="kb.id"
                class="row-item"
              >
                <button type="button" class="row-main-btn" @click="router.push('/kb/' + kb.id)">
                  <span class="row-main">{{ kb.name }}</span>
                  <span class="row-meta">{{ kb.docCount }} 篇 · {{ kb.isPublic === 1 ? '公开' : '私有' }}</span>
                </button>
                <div class="row-actions">
                  <n-button size="tiny" quaternary @click="openKbEdit(kb)">编辑</n-button>
                  <n-popconfirm @positive-click="removeKb(kb)">
                    <template #trigger>
                      <n-button size="tiny" type="error" quaternary>删除</n-button>
                    </template>
                    确定删除该知识库？其分类与文档会一起删除
                  </n-popconfirm>
                </div>
              </div>
            </n-scrollbar>
          </div>
        </section>

        <section class="p-card">
          <header class="p-head">我上传的文档</header>
          <div class="p-body">
            <n-scrollbar style="height: 100%">
              <div v-if="myDocs.length === 0" class="empty">还没有上传文档</div>
              <div
                v-for="doc in myDocs"
                :key="doc.id"
                class="row-item"
              >
                <button type="button" class="row-main-btn" @click="router.push('/doc/' + doc.id)">
                  <span class="row-main">{{ doc.title }}</span>
                </button>
                <button
                  v-if="doc.kbName"
                  type="button"
                  class="row-kb-link"
                  @click="router.push('/kb/' + doc.kbId)"
                >
                  {{ doc.kbName }} →
                </button>
                <div class="row-actions">
                  <n-button size="tiny" quaternary @click="openDocEdit(doc)">编辑</n-button>
                  <n-popconfirm @positive-click="removeDoc(doc)">
                    <template #trigger>
                      <n-button size="tiny" type="error" quaternary>删除</n-button>
                    </template>
                    确定删除该文档？原文件也会删除
                  </n-popconfirm>
                </div>
              </div>
            </n-scrollbar>
          </div>
        </section>
      </div>
    </div>

    <!-- 编辑知识库 -->
    <n-modal v-model:show="showKbForm" preset="card" title="编辑知识库" style="width: 480px">
      <n-form ref="kbFormRef" :model="kbForm" :rules="kbRules" label-placement="left" label-width="80">
        <n-form-item label="名称" path="name">
          <n-input v-model:value="kbForm.name" placeholder="例如：产品手册库" />
        </n-form-item>
        <n-form-item label="描述">
          <n-input
            v-model:value="kbForm.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            maxlength="500"
            show-count
            placeholder="可空，最多 500 字"
          />
        </n-form-item>
        <n-form-item label="公开">
          <n-switch v-model:value="kbForm.isPublic" :checked-value="1" :unchecked-value="0">
            <template #checked>公开</template>
            <template #unchecked>私有</template>
          </n-switch>
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showKbForm = false">取消</n-button>
          <n-button type="primary" :loading="kbSubmitting" @click="submitKbEdit">保存</n-button>
        </n-space>
      </template>
    </n-modal>

    <!-- 编辑文档 -->
    <n-modal v-model:show="showDocForm" preset="card" title="编辑文档" style="width: 480px">
      <n-form ref="docFormRef" :model="docForm" :rules="docRules" label-placement="left" label-width="80">
        <n-form-item label="标题" path="title">
          <n-input v-model:value="docForm.title" />
        </n-form-item>
        <n-form-item label="分类">
          <n-select v-model:value="docForm.categoryId" :options="docCategoryOptions" clearable placeholder="可不选" />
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
          <n-button type="primary" :loading="docSubmitting" @click="submitDocEdit">保存</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<style scoped>
.profile-page {
  display: flex;
  flex: 1;
  min-height: 0;
  height: 100%;
  flex-direction: column;
  gap: 12px;
  overflow: hidden;
}

/* 与后台列表页一致：标题下不再叠加额外外边距 */
.profile-page :deep(.page-header) {
  margin-bottom: 0;
}

.grid {
  display: grid;
  flex: 1;
  min-height: 0;
  grid-template-columns: 1.05fr 1fr;
  grid-template-rows: minmax(0, 1fr);
  gap: 12px;
  overflow: hidden;
}

.col {
  display: flex;
  min-height: 0;
  flex-direction: column;
  gap: 12px;
  overflow: hidden;
}

.p-card {
  display: flex;
  flex: 1 1 0;
  max-height: calc(50% - 6px);
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  border-radius: 16px;
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-xs);
}

.p-head {
  flex: none;
  padding: 16px 20px 6px;
  font-size: 15px;
  font-weight: 650;
  color: var(--ink);
}

.p-body {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  padding: 0 6px 0 20px;
}

/* 列表卡片没有 footer，滚动区域底部也留出与上方一致的边距 */
.p-body:last-child {
  padding-bottom: 20px;
}

/* 给右侧滚动条留出空间，避免滑块压住文字 */
.p-body :deep(.n-scrollbar-content) {
  padding-right: 14px;
}

.p-foot {
  flex: none;
  padding: 6px 20px 20px;
}

.p-body :deep(.n-form-item) {
  margin-bottom: 10px;
}

.p-body :deep(.n-form-item:last-child) {
  margin-bottom: 0;
}

.tags {
  display: flex;
  gap: 6px;
}

.empty {
  padding: 14px 0;
  color: var(--muted-2);
  font-size: 13px;
}

.row-item {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 8px;
  padding: 10px 0;
  border-bottom: 1px solid var(--border);
}

.row-main-btn {
  display: flex;
  flex: 1;
  min-width: 0;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 0;
  border: none;
  background: transparent;
  cursor: pointer;
  text-align: left;
}

.row-main-btn:hover .row-main {
  color: var(--accent);
}

.row-kb-link {
  flex: none;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--muted-2);
  font-family: inherit;
  font-size: 12px;
  white-space: nowrap;
  cursor: pointer;
}

.row-kb-link:hover {
  color: var(--accent);
  text-decoration: underline;
}

.row-actions {
  display: flex;
  flex: none;
  align-items: center;
  gap: 2px;
}

.row-main {
  font-size: 13.5px;
  color: var(--ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.row-meta {
  flex: none;
  color: var(--muted-2);
  font-size: 12px;
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
