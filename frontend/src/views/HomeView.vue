<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { NButton, NEmpty, NForm, NFormItem, NInput, NModal, NPagination, NSpace, NSpin, NSwitch } from 'naive-ui'
import type { FormInst, FormRules } from 'naive-ui'
import { useRouter } from 'vue-router'
import PageHeader from '@/components/PageHeader.vue'
import { kbApi } from '@/api/kb'
import type { KbInfo } from '@/api/kb'
import { message } from '@/utils/feedback'

const router = useRouter()

const loading = ref(false)
const rows = ref<KbInfo[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(9)
const keyword = ref('')

const showForm = ref(false)
const submitting = ref(false)
const formRef = ref<FormInst | null>(null)
const formData = reactive({ name: '', description: '', isPublic: 1 })

const rules: FormRules = {
  name: [{ required: true, message: '请输入知识库名称', trigger: 'blur' }]
}

const publicCount = computed(() => rows.value.filter((row) => row.isPublic === 1).length)

async function load() {
  loading.value = true
  try {
    const result = await kbApi.list({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      keyword: keyword.value.trim() || undefined
    })
    rows.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  pageNum.value = 1
  void load()
}

function openCreate() {
  formData.name = ''
  formData.description = ''
  formData.isPublic = 1
  showForm.value = true
}

async function submit() {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  submitting.value = true
  try {
    await kbApi.create({
      name: formData.name.trim(),
      description: formData.description.trim() || undefined,
      isPublic: formData.isPublic
    })
    message.success('创建成功')
    showForm.value = false
    await load()
  } finally {
    submitting.value = false
  }
}

function initialOf(name: string) {
  return (name || '?').trim().slice(0, 1).toUpperCase()
}

onMounted(load)
</script>

<template>
  <div class="page">
    <PageHeader title="知识库" :subtitle="`共 ${total} 个知识库，本页公开 ${publicCount} 个`" align="center">
      <template #actions>
        <n-input
          v-model:value="keyword"
          placeholder="搜索知识库"
          clearable
          class="search"
          @keyup.enter="handleSearch"
        />
        <n-button @click="handleSearch">搜索</n-button>
        <n-button type="primary" @click="openCreate">新建知识库</n-button>
      </template>
    </PageHeader>

    <n-spin :show="loading">
      <div v-if="!loading && rows.length === 0" class="panel empty">
        <n-empty description="还没有知识库">
          <template #extra>
            <n-button size="small" type="primary" @click="openCreate">新建第一个知识库</n-button>
          </template>
        </n-empty>
      </div>

      <div v-else class="grid">
        <article
          v-for="kb in rows"
          :key="kb.id"
          class="kb-card"
          @click="router.push(`/kb/${kb.id}`)"
        >
          <div class="kb-top">
            <span class="kb-avatar">{{ initialOf(kb.name) }}</span>
            <span class="visibility" :class="kb.isPublic === 1 ? 'is-public' : 'is-private'">
              {{ kb.isPublic === 1 ? '公开' : '私有' }}
            </span>
          </div>
          <h3 class="kb-title">{{ kb.name }}</h3>
          <p class="kb-desc">{{ kb.description || '暂无描述' }}</p>
          <div class="kb-meta">
            <span>{{ kb.docCount }} 篇文档</span>
            <span class="meta-sep">·</span>
            <span>{{ kb.ownerName || '—' }}</span>
          </div>
        </article>
      </div>
    </n-spin>

    <div v-if="total > pageSize" class="pager">
      <n-pagination v-model:page="pageNum" :page-size="pageSize" :item-count="total" @update:page="load" />
    </div>

    <n-modal v-model:show="showForm" preset="card" title="新建知识库" style="width: 480px">
      <n-form ref="formRef" :model="formData" :rules="rules" label-placement="top">
        <n-form-item label="名称" path="name">
          <n-input v-model:value="formData.name" placeholder="例如：产品手册库" />
        </n-form-item>
        <n-form-item label="描述">
          <n-input
            v-model:value="formData.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="一句话说明这个知识库放什么（可空）"
          />
        </n-form-item>
        <n-form-item label="可见性">
          <n-switch v-model:value="formData.isPublic" :checked-value="1" :unchecked-value="0">
            <template #checked>公开</template>
            <template #unchecked>私有</template>
          </n-switch>
        </n-form-item>
      </n-form>
      <template #footer>
        <n-space justify="end">
          <n-button @click="showForm = false">取消</n-button>
          <n-button type="primary" :loading="submitting" @click="submit">创建</n-button>
        </n-space>
      </template>
    </n-modal>
  </div>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  margin-top: -4px;
  gap: 16px;
  padding-top: 0;
}

/* 仅知识库页：标题块与右侧按钮垂直居中，去掉页头自带下边距 */
.page :deep(.page-header.page-header) {
  margin-bottom: 0 !important;
}

.search {
  width: 240px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 16px;
}

.kb-card {
  display: flex;
  flex-direction: column;
  padding: 18px 20px 16px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-xs);
  cursor: pointer;
  transition: border-color 0.16s ease, box-shadow 0.16s ease, transform 0.16s ease;
}

.kb-card:hover {
  border-color: #d7dae2;
  box-shadow: var(--shadow-sm);
  transform: translateY(-2px);
}

.kb-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
}

.kb-avatar {
  display: inline-flex;
  height: 38px;
  width: 38px;
  align-items: center;
  justify-content: center;
  border-radius: 10px;
  background: #f2f3f5;
  color: #3f434b;
  font-size: 15px;
  font-weight: 600;
}

.visibility {
  font-size: 11.5px;
  padding: 2px 8px;
  border-radius: 999px;
}

.visibility.is-public {
  background: #ecfdf3;
  color: #067647;
}

.visibility.is-private {
  background: #fff6ed;
  color: #b54708;
}

.kb-title {
  margin: 0 0 6px;
  font-size: 15.5px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.kb-desc {
  margin: 0 0 16px;
  min-height: 40px;
  color: var(--muted);
  font-size: 13px;
  line-height: 1.55;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.kb-meta {
  display: flex;
  align-items: center;
  gap: 6px;
  padding-top: 12px;
  border-top: 1px solid #f1f2f5;
  color: var(--muted-2);
  font-size: 12px;
}

.meta-sep {
  color: var(--border-strong);
}

.empty {
  padding: 56px 0;
}

.pager {
  display: flex;
  justify-content: center;
  padding: 4px 0 8px;
}

/* 首页：卡片按内容高度，分页紧跟内容下方并居中 */
.grid {
  gap: 16px;
}

.pager {
  display: flex;
  justify-content: center;
}

.pager {
  display: flex;
  justify-content: center;
}
</style>
