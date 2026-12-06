<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { NAlert, NButton, NCard, NGi, NGrid, NSpace, NSpin, NTag, NText } from 'naive-ui'
import { fetchHealth } from '@/api/health'
import type { HealthInfo } from '@/api/health'

const loading = ref(false)
const online = ref(false)
const health = ref<HealthInfo | null>(null)
const errorText = ref('')

const stackGroups = [
  {
    title: '后端',
    color: '#2080f0',
    items: ['Java 21', 'Spring Boot 3.5', 'MyBatis-Plus 3.5.18', 'Flyway', 'Knife4j']
  },
  {
    title: '前端',
    color: '#18a058',
    items: ['Vue 3', 'Vite', 'TypeScript', 'Naive UI', 'Pinia', 'Vue Router']
  },
  {
    title: '中间件',
    color: '#f0a020',
    items: ['MySQL 8', 'Redis 7', 'RabbitMQ', 'Milvus', 'MinIO']
  }
]

async function checkBackend() {
  loading.value = true
  errorText.value = ''
  try {
    health.value = await fetchHealth()
    online.value = true
  } catch (error) {
    online.value = false
    errorText.value = error instanceof Error ? error.message : '未知错误'
  } finally {
    loading.value = false
  }
}

onMounted(checkBackend)
</script>

<template>
  <div class="page">
    <n-card :bordered="false" class="card" title="工程地基自检">
      <template #header-extra>
        <n-tag v-if="online" type="success" round>后端在线</n-tag>
        <n-tag v-else-if="loading" type="info" round>检测中…</n-tag>
        <n-tag v-else type="error" round>后端离线</n-tag>
      </template>

      <n-space vertical size="large">
        <n-spin :show="loading">
          <div class="status-line">
            <n-text depth="3">GET /api/health（经 Vite 代理转发到 8080）</n-text>
            <n-text v-if="health" strong>
              {{ health.service }} · v{{ health.version }} · {{ health.timestamp }}
            </n-text>
            <n-text v-else-if="!loading" depth="3">还没有拿到后端响应</n-text>
          </div>
        </n-spin>

        <n-alert v-if="errorText" :show-icon="true" title="连不上后端" type="warning">
          {{ errorText }}
        </n-alert>

        <n-button :loading="loading" type="primary" @click="checkBackend">重新检测</n-button>
      </n-space>
    </n-card>

    <n-grid :cols="3" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi v-for="group in stackGroups" :key="group.title" span="3 s:1">
        <n-card :bordered="false" :title="group.title" class="card">
          <n-space>
            <n-tag
              v-for="item in group.items"
              :key="item"
              :bordered="false"
              :color="{ color: group.color + '1a', textColor: group.color }"
            >
              {{ item }}
            </n-tag>
          </n-space>
        </n-card>
      </n-gi>
    </n-grid>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.card {
  border-radius: 12px;
  background: #fff;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);
}

.status-line {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
</style>
