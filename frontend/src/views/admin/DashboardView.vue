<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { NCard, NGi, NGrid, NTag } from 'naive-ui'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { adminStatsApi } from '@/api/admin'
import type { AdminStats } from '@/api/admin'

const router = useRouter()
const stats = ref<AdminStats | null>(null)
const loading = ref(false)

const cards = [
  { key: 'userCount', label: '用户总数', hint: '管理员 + 普通用户', tone: 'indigo', to: '/admin/users' },
  { key: 'kbCount', label: '知识库', hint: '公开与私有合计', tone: 'violet', to: '/admin/kbs' },
  { key: 'docCount', label: '文档总数', hint: '已上传的全部文档', tone: 'cyan', to: '/admin/docs' },
  { key: 'qaCount', label: '问答次数', hint: '累计 RAG 提问', tone: 'amber', to: '' }
] as const

const statusMap: Record<number, { text: string; type: 'warning' | 'success' | 'error' }> = {
  0: { text: '处理中', type: 'warning' },
  1: { text: '已完成', type: 'success' },
  2: { text: '失败', type: 'error' }
}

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

function go(to: string) {
  if (to) {
    void router.push(to)
  }
}

onMounted(load)
</script>

<template>
  <div class="dashboard">
    <PageHeader title="数据概览" />

    <n-grid :cols="4" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi v-for="card in cards" :key="card.key" span="4 s:2 m:1">
        <button class="stat-card" :class="card.tone" type="button" @click="go(card.to)">
          <span class="stat-label">{{ card.label }}</span>
          <span class="stat-value">{{ valueOf(card.key) }}</span>
          <span class="stat-hint">{{ card.hint }}</span>
        </button>
      </n-gi>
    </n-grid>

    <n-grid :cols="3" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
      <n-gi span="3 m:1">
        <n-card :bordered="false" class="panel-card" title="需要关注">
          <button class="alert-row" type="button" @click="router.push('/admin/docs?status=0')">
            <span class="dot warn" />
            <span class="alert-label">处理中</span>
            <span class="alert-count">{{ stats?.processingDocs ?? 0 }}</span>
            <span class="alert-action">去查看</span>
          </button>
          <button class="alert-row" type="button" @click="router.push('/admin/docs?status=2')">
            <span class="dot error" />
            <span class="alert-label">处理失败</span>
            <span class="alert-count">{{ stats?.failedDocs ?? 0 }}</span>
            <span class="alert-action">去排查</span>
          </button>
          <p class="alert-tip">
            {{ (stats?.processingDocs ?? 0) + (stats?.failedDocs ?? 0) === 0 ? '当前没有异常文档' : '失败文档可删除后重新上传' }}
          </p>
        </n-card>
      </n-gi>

      <n-gi span="3 m:2">
        <n-card :bordered="false" class="panel-card" title="最近上传">
          <div v-if="!stats?.recentDocs?.length" class="empty-tip">暂无文档</div>
          <button
            v-for="doc in stats?.recentDocs ?? []"
            :key="doc.id"
            type="button"
            class="recent-row"
            @click="router.push('/doc/' + doc.id)"
          >
            <span class="recent-title">{{ doc.title }}</span>
            <span class="recent-kb">{{ doc.kbName }}</span>
            <n-tag size="tiny" :bordered="false" :type="statusMap[doc.status]?.type">
              {{ statusMap[doc.status]?.text ?? '未知' }}
            </n-tag>
            <span class="recent-time">{{ doc.createTime }}</span>
          </button>
        </n-card>
      </n-gi>
    </n-grid>

    <n-card :bordered="false" class="panel-card" title="最近注册">
      <div v-if="!stats?.recentUsers?.length" class="empty-tip">暂无用户</div>
      <div v-else class="user-list">
        <div v-for="user in stats.recentUsers" :key="user.id" class="user-row">
          <span class="avatar">{{ (user.nickname || user.username).slice(0, 1).toUpperCase() }}</span>
          <span class="user-name">{{ user.nickname || user.username }}</span>
          <span class="user-account">@{{ user.username }}</span>
          <span class="user-time">{{ user.createTime }}</span>
        </div>
      </div>
    </n-card>
  </div>
</template>

<style scoped>
.dashboard {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.dashboard :deep(.page-header) {
  margin-bottom: 0;
}


.stat-card {
  display: flex;
  width: 100%;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  padding: 18px 20px 16px;
  border-radius: 14px;
  border: 1px solid var(--border);
  background: var(--surface);
  cursor: pointer;
  text-align: left;
  transition: border-color 0.15s ease, box-shadow 0.15s ease, transform 0.15s ease;
}

.stat-card:hover {
  border-color: var(--border-strong);
  box-shadow: var(--shadow-sm);
  transform: translateY(-1px);
}

.stat-label {
  color: var(--muted);
  font-size: 13px;
}

.stat-value {
  font-size: 30px;
  font-weight: 650;
  letter-spacing: -0.02em;
  color: var(--ink);
}

.stat-hint {
  color: var(--muted-2);
  font-size: 12px;
}

.stat-card.indigo {
  box-shadow: inset 3px 0 0 #4f46e5;
}

.stat-card.violet {
  box-shadow: inset 3px 0 0 #7c3aed;
}

.stat-card.cyan {
  box-shadow: inset 3px 0 0 #0891b2;
}

.stat-card.amber {
  box-shadow: inset 3px 0 0 #d97706;
}

.panel-card {
  height: 100%;
  border-radius: 14px;
  border: 1px solid var(--border);
  background: var(--surface);
  box-shadow: var(--shadow-xs);
}

.alert-row {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  margin-bottom: 8px;
  border: 1px solid var(--border);
  border-radius: 10px;
  background: var(--surface);
  cursor: pointer;
  text-align: left;
}

.alert-row:hover {
  border-color: var(--border-strong);
  background: #fafbfc;
}

.dot {
  height: 7px;
  width: 7px;
  border-radius: 50%;
}

.dot.warn {
  background: #f59e0b;
  box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.15);
}

.dot.error {
  background: #ef4444;
  box-shadow: 0 0 0 3px rgba(239, 68, 68, 0.14);
}

.alert-label {
  flex: 1;
  font-size: 13px;
  color: var(--ink-2);
}

.alert-count {
  font-size: 16px;
  font-weight: 650;
  color: var(--ink);
}

.alert-action {
  font-size: 12px;
  color: #0f766e;
}

.alert-tip {
  margin: 10px 0 0;
  color: var(--muted-2);
  font-size: 11.5px;
}

.recent-row {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  cursor: pointer;
  text-align: left;
}

.recent-row:hover {
  background: #fafbfc;
}

.recent-title {
  flex: 1;
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  color: var(--ink);
}

.recent-kb {
  font-size: 12px;
  color: var(--muted);
}

.recent-time {
  font-size: 12px;
  color: var(--muted-2);
}

.user-list {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.user-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 10px;
  border-radius: 8px;
}

.user-row:hover {
  background: #fafbfc;
}

.avatar {
  display: inline-flex;
  height: 26px;
  width: 26px;
  align-items: center;
  justify-content: center;
  border-radius: 50%;
  background: #f2f3f5;
  color: #3f434b;
  font-size: 12px;
  font-weight: 600;
}

.user-name {
  font-size: 13px;
  color: var(--ink);
}

.user-account {
  flex: 1;
  font-size: 12px;
  color: var(--muted-2);
}

.user-time {
  font-size: 12px;
  color: var(--muted-2);
}

.empty-tip {
  padding: 12px 0;
  color: var(--muted-2);
  font-size: 12.5px;
}
</style>
