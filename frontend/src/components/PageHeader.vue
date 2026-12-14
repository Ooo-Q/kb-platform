<script setup lang="ts">
import { useRouter } from 'vue-router'
import AppIcon from './AppIcon.vue'

const props = defineProps<{
  title: string
  subtitle?: string | null
  /** 传入路径则显示返回按钮 */
  back?: string
  backLabel?: string
  breadcrumb?: { label: string; to?: string }[]
  /** 与右侧操作区的垂直对齐，默认靠上 */
  align?: 'start' | 'center'
}>()

const router = useRouter()

function goBack() {
  // 从哪来回哪去：有浏览历史就后退；直接打开页面时回退到指定兜底路径
  const hasHistory = Boolean(window.history.state && window.history.state.back)
  if (hasHistory) {
    router.back()
  } else if (props.back) {
    void router.push(props.back)
  } else {
    router.back()
  }
}
</script>

<template>
  <header
    class="page-header"
    :style="align === 'center' ? { alignItems: 'center' } : undefined"
  >
    <div class="main">
      <nav v-if="breadcrumb && breadcrumb.length" class="crumbs">
        <template v-for="(item, index) in breadcrumb" :key="index">
          <RouterLink v-if="item.to" :to="item.to" class="crumb link">{{ item.label }}</RouterLink>
          <span v-else class="crumb">{{ item.label }}</span>
          <span v-if="index < breadcrumb.length - 1" class="sep">/</span>
        </template>
      </nav>

      <div class="title-row">
        <button v-if="back" type="button" class="back" @click="goBack">
          <AppIcon name="arrow-left" :size="15" />
          <span>{{ backLabel || '返回' }}</span>
        </button>
        <h1 class="title">{{ title }}</h1>
        <slot name="tag" />
      </div>

      <p v-if="subtitle" class="subtitle">{{ subtitle }}</p>
    </div>

    <div
      class="actions"
      :style="align === 'center' ? { alignSelf: 'center', transform: 'translateY(4px)' } : undefined"
    >
      <slot name="actions" />
    </div>
  </header>
</template>

<style scoped>
.page-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
  margin-bottom: 18px;
}

.page-header.is-center {
  align-items: center;
}

.main {
  min-width: 0;
}

.crumbs {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
  font-size: 12.5px;
  color: var(--muted);
}

.crumb.link {
  color: var(--muted);
}

.crumb.link:hover {
  color: var(--ink);
}

.sep {
  color: var(--border-strong);
}

.title-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.title {
  margin: 0;
  font-size: 20px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.back {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  height: 30px;
  padding: 0 10px 0 8px;
  border: 1px solid var(--border);
  border-radius: 8px;
  background: var(--surface);
  color: var(--muted);
  font-size: 12.5px;
  cursor: pointer;
  transition: color 0.15s ease, border-color 0.15s ease, background 0.15s ease;
}

.back:hover {
  color: var(--ink);
  border-color: var(--border-strong);
  background: var(--surface-2);
}

.subtitle {
  margin: 6px 0 0;
  color: var(--muted);
  font-size: 13px;
  max-width: 720px;
}

.actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}


</style>
