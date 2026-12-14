<script setup lang="ts">
import { onMounted } from 'vue'
import { NConfigProvider, dateZhCN, zhCN } from 'naive-ui'
import type { GlobalThemeOverrides } from 'naive-ui'
import { authApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'

const themeOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#16181d',
    primaryColorHover: '#2b2f37',
    primaryColorPressed: '#000000',
    primaryColorSuppl: '#16181d',
    infoColor: '#0f766e',
    successColor: '#0f766e',
    warningColor: '#b45309',
    errorColor: '#b42318',
    borderRadius: '10px',
    borderRadiusSmall: '8px',
    fontFamily:
      "-apple-system, BlinkMacSystemFont, 'SF Pro Text', 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif",
    textColorBase: '#16181d',
    textColor1: '#16181d',
    textColor2: '#3f434b',
    textColor3: '#6f747d',
    bodyColor: '#f7f8f9',
    cardColor: '#ffffff',
    modalColor: '#ffffff',
    popoverColor: '#ffffff',
    borderColor: '#e8e9ec',
    dividerColor: '#eef0f2',
    hoverColor: '#f5f6f7',
    tableHeaderColor: '#ffffff'
  },
  Card: { borderRadius: '16px', paddingMedium: '20px 22px' },
  Button: { borderRadiusMedium: '9px', fontWeight: '500', heightMedium: '34px' },
  Input: { borderRadius: '9px', heightMedium: '34px' },
  DataTable: {
    borderRadius: '12px',
    thColor: 'transparent',
    thTextColor: '#9aa0a8',
    thFontWeight: '500',
    thPaddingMedium: '10px 12px',
    tdPaddingMedium: '13px 12px',
    tdColorHover: '#fafafa',
    borderColor: '#eef0f2'
  },
  Tooltip: {
    color: '#ffffff',
    textColor: '#16181d',
    borderRadius: '10px',
    boxShadow: '0 8px 24px rgba(16, 18, 20, 0.12)'
  },
  Menu: {
    itemHeight: '36px',
    borderRadius: '8px',
    itemColorActive: '#f2f3f5',
    itemColorActiveHover: '#f2f3f5',
    itemTextColorActive: '#16181d',
    itemTextColorActiveHover: '#16181d'
  }
}

const userStore = useUserStore()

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
    <div class="root">
      <RouterView />
    </div>
  </n-config-provider>
</template>

<style scoped>
.root {
  min-height: 100vh;
  background: var(--bg);
}
</style>
