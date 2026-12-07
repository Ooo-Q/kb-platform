<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { NCard, NGi, NGrid, NText } from 'naive-ui'
import { adminStatsApi } from '@/api/admin'
import type { AdminStats } from '@/api/admin'

const stats = ref<AdminStats | null>(null)
const loading = ref(false)

const cards = [
  { key: 'userCount', label: '用户总数', hint: '含管理员与普通用户', tone: 'indigo' },
  { key: 'kbCount', label: '知识库', hint: '公开与私有合计', tone: 'violet' },
  { key: 'docCount', label: '文档总数', hint: '已上传的全部文档', tone: 'cyan' },
  { key: 'qaCount', label: '问答次数', hint: '累计 RAG 提问', tone: 'amber' }
] as const

async function load() {
  loading.value = true
  try {
    stats.value = await adminStatsApi.get()
  } finally {
    loading.value = false
  }
}

function valueOf(key: (typeof cards)[number]['key']) {
  return stats.value ? stats.value[key] : 0
}

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <div class="page-head">
      <div>
        <h1>数据概览</h1>
        <p class="sub">平台运行数据，实时统计</p>
      </div>
    </div>

    <n-grid :cols="4" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi v-for="card in cards" :key="card.key" span="4 s:2 m:1">
        <div class="stat-card" :class="card.tone">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value" :class="{ loading }">{{ valueOf(card.key) }}</div>
          <div class="stat-hint">{{ card.hint }}</div>
        </div>
      </n-gi>
    </n-grid>

    <n-grid :cols="3" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi span="3 m:2">
        <n-card :bordered="false" class="panel-card" title="系统说明">
          <n-text depth="2">
            文档上传后由 RabbitMQ 异步处理：Tika 解析 → 按 500 字切片（重叠 50 字）→ BGE-M3 向量化 → 写入 Milvus。
            AI 问答使用 top-5 向量检索 + DeepSeek 流式回答，并附引用出处；智能助手通过 Function Calling 直接查询系统数据。
          </n-text>
          <div class="flow">
            <span class="flow-node">上传</span>
            <span class="flow-arrow">→</span>
            <span class="flow-node">解析</span>
            <span class="flow-arrow">→</span>
            <span class="flow-node">切片</span>
            <span class="flow-arrow">→</span>
            <span class="flow-node">向量化</span>
            <span class="flow-arrow">→</span>
            <span class="flow-node">Milvus</span>
            <span class="flow-arrow">→</span>
            <span class="flow-node">RAG 问答</span>
          </div>
        </n-card>
      </n-gi>
      <n-gi span="3 m:1">
        <n-card :bordered="false" class="panel-card" title="健康检查">
          <ul class="checks">
            <li><span class="dot ok" />MySQL · 业务数据</li>
            <li><span class="dot ok" />RabbitMQ · 异步队列</li>
            <li><span class="dot ok" />Milvus · 向量检索</li>
            <li><span class="dot ok" />Redis · 接口限流</li>
            <li><span class="dot ok" />对象存储 · 原文件</li>
          </ul>
          <n-text depth="3" class="check-tip">仅展示配置项，实际连通性见后端日志</n-text>
        </n-card>
      </n-gi>
    </n-grid>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.stat-card {
  position: relative;
  padding: 18px 20px 16px;
  border-radius: var(--radius-lg);
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-xs);
  overflow: hidden;
}

.stat-card::before {
  content: '';
  position: absolute;
  inset: 0 auto 0 0;
  width: 3px;
  background: var(--tone, var(--brand));
}

.stat-card.indigo {
  --tone: #4f46e5;
}

.stat-card.violet {
  --tone: #7c3aed;
}

.stat-card.cyan {
  --tone: #0891b2;
}

.stat-card.amber {
  --tone: #d97706;
}

.stat-label {
  color: var(--muted);
  font-size: 13px;
}

.stat-value {
  margin: 6px 0 4px;
  font-size: 30px;
  font-weight: 650;
  letter-spacing: -0.02em;
}

.stat-value.loading {
  color: var(--muted-2);
}

.stat-hint {
  color: var(--muted-2);
  font-size: 12px;
}

.panel-card {
  border-radius: var(--radius-lg);
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-xs);
  height: 100%;
}

.flow {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin-top: 16px;
}

.flow-node {
  padding: 4px 10px;
  border-radius: 8px;
  background: var(--surface-2);
  border: 1px solid var(--border);
  font-size: 12px;
  color: var(--ink-2);
}

.flow-arrow {
  color: var(--muted-2);
  font-size: 12px;
}

.checks {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 10px;
  font-size: 13px;
  color: var(--ink-2);
}

.checks li {
  display: flex;
  align-items: center;
  gap: 8px;
}

.dot {
  height: 6px;
  width: 6px;
  border-radius: 50%;
}

.dot.ok {
  background: #22c55e;
  box-shadow: 0 0 0 3px rgba(34, 197, 94, 0.14);
}

.check-tip {
  display: block;
  margin-top: 14px;
  font-size: 12px;
}
</style>
