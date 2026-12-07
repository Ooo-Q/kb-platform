<script setup lang="ts">
import { computed } from 'vue'
import { NButton, NLayout, NLayoutContent, NLayoutHeader, NLayoutSider, NMenu, NSpace, NTag, NText } from 'naive-ui'
import type { MenuOption } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { authApi } from '@/api/auth'
import { message } from '@/utils/feedback'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const menuOptions: MenuOption[] = [
  { label: '数据概览', key: '/admin/dashboard' },
  { label: '用户管理', key: '/admin/users' },
  { label: '角色管理', key: '/admin/roles' },
  { label: '知识库管理', key: '/admin/kbs' },
  { label: '文档管理', key: '/admin/docs' }
]

const activeKey = computed(() => route.path)

function handleMenu(key: string) {
  if (key !== route.path) {
    void router.push(key)
  }
}

async function handleLogout() {
  try {
    await authApi.logout()
  } catch {
    // 服务端无黑名单，登出失败也直接清本地登录态
  }
  userStore.logout()
  message.success('已退出登录')
  await router.replace({ name: 'admin-login' })
}
</script>

<template>
  <n-layout class="admin">
    <n-layout-header class="admin-header">
      <div class="header-left">
        <span class="logo">KB</span>
        <n-text strong>企业知识库平台 · 管理后台</n-text>
      </div>
      <n-space align="center" :size="12">
        <n-tag v-for="role in userStore.user?.roles ?? []" :key="role" size="small" :bordered="false" type="info">
          {{ role }}
        </n-tag>
        <n-text depth="2">{{ userStore.user?.nickname || userStore.user?.username }}</n-text>
        <n-button size="small" quaternary @click="handleLogout">退出登录</n-button>
      </n-space>
    </n-layout-header>

    <n-layout has-sider class="admin-body">
      <n-layout-sider :width="200" bordered>
        <n-menu :value="activeKey" :options="menuOptions" @update:value="handleMenu" />
      </n-layout-sider>
      <n-layout-content class="admin-content">
        <RouterView />
      </n-layout-content>
    </n-layout>
  </n-layout>
</template>

<style scoped>
.admin {
  height: 100vh;
}

.admin-header {
  display: flex;
  height: 56px;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px;
  background: #fff;
  border-bottom: 1px solid #eef0f3;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.logo {
  display: inline-flex;
  height: 30px;
  width: 30px;
  align-items: center;
  justify-content: center;
  border-radius: 8px;
  background: #2080f0;
  color: #fff;
  font-weight: 700;
  font-size: 13px;
}

.admin-body {
  height: calc(100vh - 56px);
}

.admin-content {
  padding: 20px;
  background: #f5f7fa;
  overflow: auto;
}
</style>
