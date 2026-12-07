<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { NButton, NDropdown, NConfigProvider, dateZhCN, zhCN } from 'naive-ui'
import type { DropdownOption, GlobalThemeOverrides } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const themeOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#4f46e5',
    primaryColorHover: '#6366f1',
    primaryColorPressed: '#4338ca',
    primaryColorSuppl: '#4f46e5',
    infoColor: '#4f46e5',
    borderRadius: '10px',
    borderRadiusSmall: '8px',
    fontFamily:
      "-apple-system, BlinkMacSystemFont, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', Inter, sans-serif",
    textColorBase: '#101114',
    textColor1: '#101114',
    textColor2: '#40444d',
    textColor3: '#767c88',
    bodyColor: '#fafafb',
    cardColor: '#ffffff',
    modalColor: '#ffffff',
    borderColor: '#e9eaee',
    dividerColor: '#eef0f3',
    hoverColor: '#f4f5f8',
    tableHeaderColor: '#fafafb'
  },
  Card: {
    borderRadius: '16px',
    paddingMedium: '20px 22px'
  },
  Button: {
    borderRadiusMedium: '9px',
    fontWeight: '500',
    heightMedium: '36px'
  },
  Input: {
    borderRadius: '9px'
  },
  DataTable: {
    borderRadius: '14px',
    thColor: '#fafafb',
    thTextColor: '#767c88',
    thFontWeight: '500',
    tdColorHover: '#fafbfc'
  },
  Menu: {
    itemHeight: '38px',
    borderRadius: '8px',
    itemColorActive: '#eef0fe',
    itemColorActiveHover: '#eef0fe',
    itemTextColorActive: '#4338ca',
    itemTextColorActiveHover: '#4338ca'
  },
  Tabs: {
    tabTextColorActiveLine: '#101114'
  }
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const displayName = computed(() => userStore.user?.nickname || userStore.user?.username || '')
const initial = computed(() => (displayName.value || '?').slice(0, 1).toUpperCase())

const userMenu = computed<DropdownOption[]>(() => {
  const items: DropdownOption[] = []
  if (userStore.isAdmin) {
    items.push({ label: '管理后台', key: 'admin' })
  }
  items.push({ label: '问答历史', key: 'history' })
  items.push({ type: 'divider', key: 'd1' })
  items.push({ label: '退出登录', key: 'logout' })
  return items
})

async function onUserMenu(key: string) {
  if (key === 'admin') {
    await router.push('/admin/dashboard')
  } else if (key === 'history') {
    await router.push('/qa')
  } else if (key === 'logout') {
    try {
      await authApi.logout()
    } catch {
      // 无状态登出：失败也清本地
    }
    userStore.logout()
    message.success('已退出登录')
    await router.push('/login')
  }
}

/** 管理后台用自己的整页布局，不显示站点头部/底部 */
const isAdminArea = computed(() => route.path.startsWith('/admin'))
const isAuthPage = computed(() => route.path === '/login' || route.path === '/register')

onMounted(async () => {
  if (!userStore.token) {
    return
  }
  try {
    const me = await authApi.me()
    userStore.setUser(me)
  } catch {
    // token 失效时 axios 拦截器已自动清除登录态
  }
})
</script>

<template>
  <n-config-provider :locale="zhCN" :date-locale="dateZhCN" :theme-overrides="themeOverrides">
    <div class="app" :class="{ 'app-admin': isAdminArea }">
      <header v-if="!isAdminArea && !isAuthPage" class="site-header">
        <div class="shell header-inner">
          <RouterLink to="/" class="brand">
            <span class="mark">K</span>
            <span class="brand-text">
              <span class="brand-name">知识库</span>
              <span class="brand-sub">KB Platform</span>
            </span>
          </RouterLink>

          <nav class="nav">
            <RouterLink to="/" class="nav-link">知识库</RouterLink>
            <RouterLink v-if="userStore.isLoggedIn" to="/qa" class="nav-link">AI 问答</RouterLink>
            <RouterLink v-if="userStore.isLoggedIn" to="/agent" class="nav-link">智能助手</RouterLink>
            <RouterLink v-if="userStore.isAdmin" to="/admin/dashboard" class="nav-link">管理后台</RouterLink>
          </nav>

          <div class="header-right">
            <n-dropdown v-if="userStore.isLoggedIn" :options="userMenu" trigger="click" @select="onUserMenu">
              <button class="user-chip" type="button">
                <span class="avatar">{{ initial }}</span>
                <span class="user-name">{{ displayName }}</span>
              </button>
            </n-dropdown>
            <RouterLink v-else to="/login">
              <n-button size="small" type="primary">登录</n-button>
            </RouterLink>
          </div>
        </div>
      </header>

      <main :class="isAdminArea ? 'app-main-plain' : isAuthPage ? 'app-main-plain' : 'app-main'">
        <RouterView />
      </main>

      <footer v-if="!isAdminArea && !isAuthPage" class="site-footer">
        <div class="shell footer-inner">
          <span>© 2026 KB Platform</span>
          <span class="dot">·</span>
          <span>企业知识库 · RAG 问答</span>
        </div>
      </footer>
    </div>
  </n-config-provider>
</template>

<style scoped>
.app {
  display: flex;
  min-height: 100%;
  flex-direction: column;
  background: var(--bg);
}

.app-admin {
  height: 100vh;
  min-height: 0;
}

.site-header {
  position: sticky;
  top: 0;
  z-index: 20;
  height: var(--header-h);
  background: rgba(255, 255, 255, 0.82);
  backdrop-filter: saturate(180%) blur(12px);
  border-bottom: 1px solid var(--border);
}

.header-inner {
  display: flex;
  height: var(--header-h);
  align-items: center;
  gap: 28px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  flex: none;
}

.mark {
  display: inline-flex;
  height: 28px;
  width: 28px;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: linear-gradient(135deg, #4f46e5, #7c3aed);
  color: #fff;
  font-weight: 700;
  font-size: 14px;
  box-shadow: 0 2px 6px var(--brand-glow);
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.15;
}

.brand-name {
  font-size: 14px;
  font-weight: 600;
  letter-spacing: -0.01em;
}

.brand-sub {
  font-size: 10.5px;
  color: var(--muted-2);
  letter-spacing: 0.04em;
  text-transform: uppercase;
}

.nav {
  display: flex;
  align-items: center;
  gap: 4px;
  flex: 1;
}

.nav-link {
  padding: 6px 12px;
  border-radius: 8px;
  color: var(--muted);
  font-size: 13.5px;
  font-weight: 500;
  transition: color 0.15s ease, background 0.15s ease;
}

.nav-link:hover {
  color: var(--ink);
  background: var(--surface-2);
}

.nav-link.router-link-exact-active {
  color: var(--ink);
  background: var(--surface-2);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 8px;
}

.user-chip {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 10px 4px 4px;
  border: 1px solid var(--border);
  border-radius: 999px;
  background: var(--surface);
  cursor: pointer;
  transition: border-color 0.15s ease, box-shadow 0.15s ease;
}

.user-chip:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-xs);
}

.avatar {
  display: inline-flex;
  height: 26px;
  width: 26px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: var(--brand-soft);
  color: var(--brand-press);
  font-size: 12px;
  font-weight: 600;
}

.user-name {
  font-size: 13px;
  color: var(--ink-2);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.app-main {
  width: 100%;
  flex: 1;
  padding: 28px 0 56px;
}

.app-main-plain {
  flex: 1;
  min-height: 0;
}

.site-footer {
  border-top: 1px solid var(--border);
  padding: 18px 0;
  background: var(--surface);
}

.footer-inner {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--muted-2);
  font-size: 12px;
}

.dot {
  color: var(--border-strong);
}
</style>
