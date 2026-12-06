<script setup lang="ts">
import { NConfigProvider, dateZhCN, zhCN } from 'naive-ui'
import type { GlobalThemeOverrides } from 'naive-ui'

const themeOverrides: GlobalThemeOverrides = {
  common: {
    primaryColor: '#2080f0',
    primaryColorHover: '#4098fc',
    primaryColorPressed: '#1060c9',
    borderRadius: '8px'
  }
}
</script>

<template>
  <n-config-provider :locale="zhCN" :date-locale="dateZhCN" :theme-overrides="themeOverrides">
    <div class="app">
      <header class="app-header">
        <div class="brand">
          <span class="logo">KB</span>
          <div class="brand-text">
            <h1>企业知识库平台</h1>
            <p>文档解析 · 向量检索 · RAG 问答</p>
          </div>
        </div>
        <nav class="nav">
          <RouterLink to="/">首页</RouterLink>
        </nav>
      </header>

      <main class="app-main">
        <RouterView />
      </main>

      <footer class="app-footer">kb-platform · 阶段 0 工程地基</footer>
    </div>
  </n-config-provider>
</template>

<style scoped>
.app {
  display: flex;
  min-height: 100%;
  flex-direction: column;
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

.nav a {
  padding: 6px 12px;
  border-radius: 8px;
  font-size: 14px;
}

.nav a:hover,
.nav a.router-link-active {
  background: rgba(255, 255, 255, 0.18);
}

.app-main {
  width: 100%;
  max-width: 1080px;
  margin: 0 auto;
  flex: 1;
  padding: 24px 16px;
}

.app-footer {
  padding: 16px;
  text-align: center;
  color: #909399;
  font-size: 12px;
}
</style>
