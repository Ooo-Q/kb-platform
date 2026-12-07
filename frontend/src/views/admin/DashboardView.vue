<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { NCard, NGi, NGrid, NStatistic, NText } from 'naive-ui'
import { adminStatsApi } from '@/api/admin'
import type { AdminStats } from '@/api/admin'

const stats = ref<AdminStats | null>(null)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    stats.value = await adminStatsApi.get()
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <n-grid :cols="4" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi span="4 s:2 m:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="用户总数" :value="stats?.userCount ?? 0" :loading="loading" />
        </n-card>
      </n-gi>
      <n-gi span="4 s:2 m:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="知识库" :value="stats?.kbCount ?? 0" :loading="loading" />
        </n-card>
      </n-gi>
      <n-gi span="4 s:2 m:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="文档总数" :value="stats?.docCount ?? 0" :loading="loading" />
        </n-card>
      </n-gi>
      <n-gi span="4 s:2 m:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="问答次数" :value="stats?.qaCount ?? 0" :loading="loading" />
        </n-card>
      </n-gi>
    </n-grid>

    <n-card :bordered="false" class="tip-card" title="系统说明">
      <n-text depth="2">
        文档上传后由 RabbitMQ 异步处理：Tika 解析 → 切片 → BGE-M3 向量化 → 写入 Milvus。
        AI 问答使用 top-5 检索 + DeepSeek 流式回答，并附引用出处。
      </n-text>
    </n-card>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.stat-card {
  border-radius: 12px;
  background: #fff;
}

.tip-card {
  border-radius: 12px;
  background: #fff;
}
</style>
