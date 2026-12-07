<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import {
  NButton,
  NCard,
  NEmpty,
  NForm,
  NFormItem,
  NGi,
  NGrid,
  NInput,
  NModal,
  NPagination,
  NSpace,
  NSpin,
  NSwitch,
  NTag,
  NText
} from 'naive-ui'
import type { FormInst, FormRules } from 'naive-ui'
import { useRouter } from 'vue-router'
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
    const created = await kbApi.create({
      name: formData.name.trim(),
      description: formData.description.trim() || undefined,
      isPublic: formData.isPublic
    })
    message.success('创建成功')
    showForm.value = false
    await router.push(`/kb/${created.id}`)
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<template>
  <div class="page">
    <div class="hero">
      <div>
        <h2>知识库</h2>
        <n-text depth="3">共 {{ total }} 个知识库，其中本页公开 {{ publicCount }} 个</n-text>
      </div>
      <n-space>
        <n-input
          v-model:value="keyword"
          placeholder="搜索知识库名称"
          clearable
          style="width: 220px"
          @keyup.enter="handleSearch"
        />
        <n-button @click="handleSearch">搜索</n-button>
        <n-button type="primary" @click="openCreate">新建知识库</n-button>
      </n-space>
    </div>

    <n-spin :show="loading">
      <n-empty v-if="!loading && rows.length === 0" description="还没有知识库，点右上角新建一个" />
      <n-grid v-else :cols="3" :x-gap="16" :y-gap="16" item-responsive responsive="screen">
        <n-gi v-for="kb in rows" :key="kb.id" span="3 s:1">
          <n-card :bordered="false" class="kb-card" hoverable @click="router.push(`/kb/${kb.id}`)">
            <div class="kb-head">
              <h3>{{ kb.name }}</h3>
              <n-tag :type="kb.isPublic === 1 ? 'success' : 'warning'" size="small" :bordered="false">
                {{ kb.isPublic === 1 ? '公开' : '私有' }}
              </n-tag>
            </div>
            <p class="kb-desc">{{ kb.description || '暂无描述' }}</p>
            <div class="kb-foot">
              <n-text depth="3">{{ kb.docCount }} 篇文档</n-text>
              <n-text depth="3">{{ kb.ownerName || '—' }}</n-text>
            </div>
          </n-card>
        </n-gi>
      </n-grid>
    </n-spin>

    <div v-if="total > pageSize" class="pager">
      <n-pagination
        v-model:page="pageNum"
        :page-size="pageSize"
        :item-count="total"
        @update:page="load"
      />
    </div>

    <n-modal v-model:show="showForm" preset="card" title="新建知识库" style="width: 480px">
      <n-form ref="formRef" :model="formData" :rules="rules" label-placement="left" label-width="80">
        <n-form-item label="名称" path="name">
          <n-input v-model:value="formData.name" placeholder="例如：产品手册库" />
        </n-form-item>
        <n-form-item label="描述">
          <n-input
            v-model:value="formData.description"
            type="textarea"
            :autosize="{ minRows: 2, maxRows: 4 }"
            placeholder="可空"
          />
        </n-form-item>
        <n-form-item label="公开">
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
  gap: 16px;
}

.hero {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.hero h2 {
  margin: 0 0 4px;
  font-size: 20px;
}

.kb-card {
  height: 100%;
  border-radius: 12px;
  background: #fff;
  cursor: pointer;
}

.kb-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.kb-head h3 {
  margin: 0;
  font-size: 16px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.kb-desc {
  margin: 12px 0;
  min-height: 40px;
  color: #6b7280;
  font-size: 13px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.kb-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
}

.pager {
  display: flex;
  justify-content: center;
  padding: 8px 0 24px;
}
</style>
