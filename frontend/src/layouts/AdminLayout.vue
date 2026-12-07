<script setup lang="ts">
import { computed } from 'vue'
import { NButton, NDropdown, NLayout, NLayoutContent, NLayoutHeader, NLayoutSider, NMenu, NTag } from 'naive-ui'
import type { DropdownOption, MenuOption } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { authApi } from '@/api/auth'
import { message } from '@/utils/feedback'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const menuOptions: MenuOption[] = [
  {
    type: 'group',
    label: '概览',
    key: 'g-overview',
    children: [{ label: '数据概览', key: '/admin/dashboard' }]
  },
  {
    type: 'group',
    label: '权限',
    key: 'g-access',
    children: [
      { label: '用户管理', key: '/admin/users' },
      { label: '角色管理', key: '/admin/roles' }
    ]
  },
  {
    type: 'group',
    label: '内容',
    key: 'g-content',
    children: [
      { label: '知识库管理', key: '/admin/kbs' },
      { label: '文档管理', key: '/admin/docs' }
    ]
  }
]

const activeKey = computed(() => route.path)
const pageTitle = computed(() => (route.meta.title as string) || '管理后台')
const displayName = computed(() => userStore.user?.nickname || userStore.user?.username || '')
const initial = computed(() => (displayName.value || '?').slice(0, 1).toUpperCase())

const userMenu: DropdownOption[] = [
  { label: '返回用户端', key: 'front' },
  { type: 'divider', key: 'd1' },
  { label: '退出登录', key: 'logout' }
]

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

async function onUserMenu(key: string) {
  if (key === 'front') {
    await router.push('/')
  } else if (key === 'logout') {
    await handleLogout()
  }
}
</script>

<template>
  <n-layout class="admin" has-sider>
    <n-layout-sider :width="232" class="sider" :native-scrollbar="false">
      <div class="sider-inner">
        <RouterLink to="/admin/dashboard" class="brand">
          <span class="mark">K</span>
          <span class="brand-text">
            <span class="brand-name">知识库</span>
            <span class="brand-sub">管理后台</span>
          </span>
        </RouterLink>

        <n-menu
          :value="activeKey"
          :options="menuOptions"
          :indent="14"
          class="menu"
          @update:value="handleMenu"
        />

        <div class="sider-foot">
          <span class="dot" />
          <span>v1.0 · 运行中</span>
        </div>
      </div>
    </n-layout-sider>

    <n-layout class="main-col">
      <n-layout-header class="topbar">
        <div class="crumb">
          <span class="crumb-muted">管理后台</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-current">{{ pageTitle }}</span>
        </div>

        <div class="topbar-right">
          <n-tag
            v-for="role in userStore.user?.roles ?? []"
            :key="role"
            size="small"
            :bordered="false"
            round
            class="role-tag"
          >
            {{ role }}
          </n-tag>
          <n-dropdown :options="userMenu" trigger="click" @select="onUserMenu">
            <button class="user-chip" type="button">
              <span class="avatar">{{ initial }}</span>
              <span class="user-name">{{ displayName }}</span>
            </button>
          </n-dropdown>
          <n-button size="small" quaternary @click="handleLogout">退出</n-button>
        </div>
      </n-layout-header>

      <n-layout-content class="content">
        <div class="content-inner">
          <RouterView />
        </div>
      </n-layout-content>
    </n-layout>
  </n-layout>
</template>

<style scoped>
.admin {
  height: 100vh;
}

.sider {
  background: #fbfbfd;
  border-right: 1px solid var(--border);
}

.sider-inner {
  display: flex;
  height: 100%;
  flex-direction: column;
  padding: 18px 14px 14px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 8px 18px;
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
  font-size: 14px;
  font-weight: 700;
}

.brand-text {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-name {
  font-size: 14px;
  font-weight: 600;
}

.brand-sub {
  font-size: 11px;
  color: var(--muted-2);
}

.menu {
  flex: 1;
  font-size: 13.5px;
}

.sider-foot {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 10px 2px;
  border-top: 1px solid var(--border);
  color: var(--muted-2);
  font-size: 11.5px;
}

.dot {
  height: 6px;
  width: 6px;
  border-radius: 50%;
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.14);
}

.main-col {
  background: var(--bg);
}

.topbar {
  display: flex;
  height: 60px;
  align-items: center;
  justify-content: space-between;
  padding: 0 28px;
  background: rgba(255, 255, 255, 0.86);
  backdrop-filter: saturate(180%) blur(10px);
  border-bottom: 1px solid var(--border);
}

.crumb {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 13px;
}

.crumb-muted {
  color: var(--muted-2);
}

.crumb-sep {
  color: var(--border-strong);
}

.crumb-current {
  color: var(--ink);
  font-weight: 550;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.role-tag {
  background: var(--brand-soft);
  color: var(--brand-press);
  font-size: 11px;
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
}

.user-chip:hover {
  border-color: var(--border-strong);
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
}

.content {
  background: var(--bg);
}

.content-inner {
  max-width: 1320px;
  margin: 0 auto;
  padding: 24px 28px 40px;
}
</style>
