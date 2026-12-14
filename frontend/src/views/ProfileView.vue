<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { NButton, NForm, NFormItem, NInput, NScrollbar, NTag } from 'naive-ui'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { authApi } from '@/api/auth'
import { docApi, kbApi } from '@/api/kb'
import type { DocInfo, KbInfo } from '@/api/kb'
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

async function loadProfile() {
  const me = await authApi.me()
  userStore.setUser(me)
  profile.username = me.username || ''
  profile.nickname = me.nickname || ''
  profile.email = me.email || ''
}

async function loadLists() {
  const [kbs, docs] = await Promise.all([
    kbApi.list({ pageNum: 1, pageSize: 4, mine: true }),
    docApi.list({ pageNum: 1, pageSize: 4, mine: true })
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

const statusText: Record<number, string> = { 0: '处理中', 1: '已完成', 2: '失败' }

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
              <button
                v-for="kb in myKbs"
                :key="kb.id"
                type="button"
                class="row-item"
                @click="router.push('/kb/' + kb.id)"
              >
                <span class="row-main">{{ kb.name }}</span>
                <span class="row-meta">{{ kb.docCount }} 篇 · {{ kb.isPublic === 1 ? '公开' : '私有' }}</span>
              </button>
              <div class="row-more"><a @click="router.push('/')">查看全部知识库 →</a></div>
            </n-scrollbar>
          </div>
        </section>

        <section class="p-card">
          <header class="p-head">我上传的文档</header>
          <div class="p-body">
            <n-scrollbar style="height: 100%">
              <div v-if="myDocs.length === 0" class="empty">还没有上传文档</div>
              <button
                v-for="doc in myDocs"
                :key="doc.id"
                type="button"
                class="row-item"
                @click="router.push('/doc/' + doc.id)"
              >
                <span class="row-main">{{ doc.title }}</span>
                <span class="row-meta">{{ doc.kbName || '' }} · {{ statusText[doc.status] ?? '未知' }}</span>
              </button>
              <div class="row-more"><a @click="router.push('/')">去知识库上传 →</a></div>
            </n-scrollbar>
          </div>
        </section>
      </div>
    </div>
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
  padding: 12px 20px 6px;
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

/* 给右侧滚动条留出空间，避免滑块压住文字 */
.p-body :deep(.n-scrollbar-content) {
  padding-right: 14px;
}

.p-foot {
  flex: none;
  padding: 6px 20px 12px;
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
  justify-content: space-between;
  gap: 12px;
  padding: 10px 0;
  border: none;
  border-bottom: 1px solid var(--border);
  background: transparent;
  cursor: pointer;
  text-align: left;
}

.row-item:hover .row-main {
  color: var(--accent);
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

.row-more {
  padding: 12px 0;
  text-align: right;
  font-size: 12.5px;
}

.row-more a {
  color: var(--accent);
  cursor: pointer;
}

@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
