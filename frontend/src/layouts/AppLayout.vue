<script setup lang="ts">
import { computed } from 'vue'
import { NDropdown } from 'naive-ui'
import type { DropdownOption } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const displayName = computed(() => userStore.user?.nickname || userStore.user?.username || '未登录')
const initial = computed(() => (displayName.value || '?').slice(0, 1).toUpperCase())

const workspaceItems = [
  { key: 'home', label: '知识库', to: '/' },
  { key: 'qa', label: 'AI 问答', to: '/qa' },
  { key: 'agent', label: '智能助手', to: '/agent' }
]

const adminItems = [
  { key: 'dashboard', label: '概览', to: '/admin/dashboard' },
  { key: 'users', label: '用户', to: '/admin/users' },
  { key: 'kbs', label: '知识库', to: '/admin/kbs' },
  { key: 'docs', label: '文档', to: '/admin/docs' }
]

const isAdminArea = computed(() => route.path.startsWith('/admin'))

const navItems = computed(() => (isAdminArea.value ? adminItems : workspaceItems))

const activeKey = computed(() => {
  const path = route.path
  if (isAdminArea.value) {
    const hit = adminItems.find((item) => path === item.to || path.startsWith(item.to + '/'))
    return hit ? hit.key : ''
  }
  if (path === '/' || path.startsWith('/kb') || path.startsWith('/doc')) return 'home'
  if (path.startsWith('/qa')) return 'qa'
  if (path.startsWith('/agent')) return 'agent'
  if (path.startsWith('/profile')) return 'profile'
  return ''
})

const userMenu: DropdownOption[] = [
  { label: '个人中心', key: 'profile' },
  { type: 'divider', key: 'd1' },
  { label: '退出登录', key: 'logout' }
]

async function onUserMenu(key: string) {
  if (key === 'profile') {
    await router.push('/profile')
    return
  }
  if (key === 'logout') {
    try {
      await authApi.logout()
    } catch {
      // 无状态登出
    }
    userStore.logout()
    message.success('已退出登录')
    await router.push('/login')
  }
}

function switchMode() {
  void router.push(isAdminArea.value ? '/' : '/admin/dashboard')
}
</script>

<template>
  <div class="app">
    <header class="topbar">
      <div class="container topbar-inner">
        <RouterLink to="/" class="brand">
          <span class="mark">K</span>
          <span class="brand-text">
            <span class="brand-name">知识库</span>
            <span class="brand-sub">{{ isAdminArea ? '管理后台' : 'KB Platform' }}</span>
          </span>
        </RouterLink>

        <nav class="main-nav">
          <RouterLink
            v-for="item in navItems"
            :key="item.key"
            :to="item.to"
            class="nav-link"
            :class="{ active: activeKey === item.key }"
          >
            {{ item.label }}
          </RouterLink>
        </nav>

        <div class="topbar-right">
          <button v-if="userStore.isAdmin" class="mode-btn" type="button" @click="switchMode">
            {{ isAdminArea ? '返回用户端' : '管理后台' }}
          </button>
          <span class="divider" />
          <n-dropdown :options="userMenu" trigger="click" placement="bottom-end" @select="onUserMenu">
            <button class="user-chip" type="button">
              <span class="avatar">{{ initial }}</span>
              <span class="user-name">{{ displayName }}</span>
            </button>
          </n-dropdown>
        </div>
      </div>
    </header>

    <main class="main">
      <div class="container main-inner" :class="{ 'admin-fill': isAdminArea, 'profile-fill': route.name === 'profile', 'kb-fill': route.name === 'kb-detail', 'doc-fill': route.name === 'doc-detail' }">
        <RouterView />
      </div>
    </main>

    <footer class="footer">
      <div class="container">© 2026 KB Platform · 企业知识库 · RAG 问答</div>
    </footer>
  </div>
</template>

<style scoped>
.app {
  display: flex;
  height: 100vh;
  height: 100dvh;
  min-height: 100vh;
  overflow-y: auto;
  flex-direction: column;
  padding: 12px 16px 0;
  background: var(--bg);
}

.topbar {
  position: sticky;
  top: 12px;
  z-index: 20;
  border: 1px solid var(--border);
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.94);
  -webkit-backdrop-filter: saturate(180%) blur(8px);
  backdrop-filter: saturate(180%) blur(8px);
  box-shadow: var(--shadow-xs);
}

.topbar-inner {
  display: flex;
  height: 56px;
  align-items: center;
  gap: 26px;
  padding: 0 16px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 9px;
  flex: none;
}

.mark {
  display: inline-flex;
  height: 28px;
  width: 28px;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: var(--ink);
  color: #fff;
  font-size: 13px;
  font-weight: 700;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-name {
  font-size: 13.5px;
  font-weight: 650;
  color: var(--ink);
}

.brand-sub {
  font-size: 10.5px;
  letter-spacing: 0.04em;
  color: var(--muted-2);
}

.main-nav {
  display: flex;
  align-items: center;
  gap: 2px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
}

.nav-link {
  position: relative;
  padding: 8px 11px;
  border-radius: 8px;
  color: var(--muted);
  font-size: 13.5px;
  font-weight: 500;
  white-space: nowrap;
  transition: color 0.15s ease, background 0.15s ease;
}

.nav-link:hover {
  color: var(--ink);
  background: #f6f7f8;
}

.nav-link.active {
  color: var(--ink);
  background: #f2f3f5;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

.mode-btn {
  height: 30px;
  padding: 0 12px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  color: var(--ink-2);
  font-size: 12.5px;
  cursor: pointer;
  transition: border-color 0.15s ease, color 0.15s ease;
}

.mode-btn:hover {
  border-color: var(--border-strong);
  color: var(--ink);
}

.divider {
  width: 1px;
  height: 20px;
  background: var(--border);
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border: 1px solid transparent;
  border-radius: 999px;
  background: transparent;
  cursor: pointer;
  transition: background 0.15s ease;
}

.user-chip:hover {
  background: #f6f7f8;
}

.avatar {
  display: inline-flex;
  height: 26px;
  width: 26px;
  flex: none;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: #f0f1f3;
  color: var(--ink-2);
  font-size: 12px;
  font-weight: 600;
}

.user-name {
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--ink-2);
}

.main {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
}

.main-inner {
  padding-top: 26px;
  padding-bottom: 16px;
}

.main-inner.admin-fill {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  padding-bottom: 16px;
}

.main-inner.profile-fill,
.main-inner.kb-fill,
.main-inner.doc-fill {
  display: flex;
  flex: 1;
  min-height: 0;
  flex-direction: column;
  overflow: hidden;
  padding-bottom: 16px;
}

.footer {
  padding: 16px 0 18px;
  color: var(--muted-2);
  font-size: 12px;
}

@media (max-width: 900px) {
  .topbar-inner {
    gap: 12px;
  }

  .brand-text {
    display: none;
  }

  .nav-link {
    padding: 8px 8px;
  }

  .user-name,
  .divider {
    display: none;
  }
}
</style>
