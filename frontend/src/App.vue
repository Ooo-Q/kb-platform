<script setup lang="ts">
import { computed, onMounted } from 'vue'
import { NConfigProvider, dateZhCN, zhCN } from 'naive-ui'
import type { GlobalThemeOverrides } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const themeOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#2080f0',
    primaryColorHover: '#4098fc',
    primaryColorPressed: '#1060c9',
    borderRadius: '8px'
  }
}

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

async function handleLogout() {
  try {
    await authApi.logout()
  } catch {
    // 无状态登出：失败也清本地
  }
  userStore.logout()
  message.success('已退出登录')
  await router.push('/login')
}

/** 管理后台用自己的整页布局，不显示站点头部/底部 */
const isAdminArea = computed(() => route.path.startsWith('/admin'))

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
      <header v-if="!isAdminArea" class="app-header">
        <div class="brand">
          <span class="logo">KB</span>
          <div class="brand-text">
            <h1>企业知识库平台</h1>
            <p>文档解析 · 向量检索 · RAG 问答</p>
          </div>
        </div>
        <nav class="nav">
          <RouterLink to="/">知识库</RouterLink>
          <RouterLink v-if="userStore.isLoggedIn" to="/qa">AI 问答</RouterLink>
          <RouterLink v-if="userStore.isLoggedIn" to="/agent">智能助手</RouterLink>
          <RouterLink v-if="userStore.isAdmin" to="/admin/dashboard">管理后台</RouterLink>
          <RouterLink v-if="!userStore.isLoggedIn" to="/login">登录</RouterLink>
          <template v-else>
            <span class="nav-user">{{ userStore.user?.nickname || userStore.user?.username }}</span>
            <a href="javascript:;" @click="handleLogout">退出</a>
          </template>
        </nav>
      </header>

      <main :class="isAdminArea ? 'app-main-plain' : 'app-main'">
        <RouterView />
      </main>

      <footer v-if="!isAdminArea" class="app-footer">kb-platform · 阶段 2 管理后台</footer>
    </div>
  </n-config-provider>
</template>

<style scoped>
.app {
  display: flex;
  min-height: 100%;
  flex-direction: column;
}

.app-admin {
  height: 100vh;
  min-height: 0;
}

.app-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 24px;
  background: linear-gradient(135deg, #1d4ed8, #3b82f6);
  color: #fff;
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo {
  display: inline-flex;
  width: 40px;
  height: 40px;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.18);
  font-weight: 700;
  letter-spacing: 1px;
}

.brand-text h1 {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.brand-text p {
  margin: 2px 0 0;
  font-size: 12px;
  opacity: 0.85;
}

.nav {
  display: flex;
  gap: 8px;
}

.nav a {
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 14px;
}

.nav a:hover,
.nav a.router-link-active {
  background: rgba(255, 255, 255, 0.18);
}

.nav-user {
  padding: 6px 10px;
  font-size: 14px;
  opacity: 0.9;
}

.app-main {
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  flex: 1;
  padding: 24px 16px;
}

.app-main-plain {
  flex: 1;
  min-height: 0;
}

.app-footer {
  padding: 16px;
  text-align: center;
  color: #909399;
  font-size: 12px;
}
</style>
