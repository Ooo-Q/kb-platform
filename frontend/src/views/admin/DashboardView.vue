<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { NCard, NGi, NGrid, NStatistic, NText } from 'naive-ui'
import { adminUserApi } from '@/api/admin'

const userCount = ref<number | null>(null)
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const result = await adminUserApi.list({ pageNum: 1, pageSize: 1 })
    userCount.value = result.total
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <n-grid :cols="3" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi span="3 s:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="用户总数" :value="userCount ?? '—'" :loading="loading" />
        </n-card>
      </n-gi>
      <n-gi span="3 s:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="文档总数" value="—" />
          <n-text depth="3" class="hint">阶段 3 接入</n-text>
        </n-card>
      </n-gi>
      <n-gi span="3 s:1">
        <n-card :bordered="false" class="stat-card">
          <n-statistic label="问答次数" value="—" />
          <n-text depth="3" class="hint">阶段 5 接入</n-text>
        </n-card>
      </n-gi>
    </n-grid>

    <n-card :bordered="false" class="todo-card" title="当前进度">
      <n-text>
        已完成：工程地基（阶段 0）→ 认证授权（阶段 1）→ 管理后台用户/角色（阶段 2）。
        接下来是知识库 CRUD（阶段 3）。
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

.hint {
  font-size: 12px;
}

.todo-card {
  border-radius: 12px;
  background: #fff;
}
</style>
