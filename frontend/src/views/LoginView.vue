<script setup lang="ts">
import { reactive, ref } from 'vue'
import { NButton, NForm, NFormItem, NInput } from 'naive-ui'
import type { FormInst, FormRules } from 'naive-ui'
import { useRoute, useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import { useUserStore } from '@/stores/user'
import { message } from '@/utils/feedback'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const formData = reactive({ username: '', password: '' })

const rules: FormRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function handleLogin() {
  if (!formRef.value) {
    return
  }
  try {
    await formRef.value.validate()
  } catch {
    return
  }
  loading.value = true
  try {
    const result = await authApi.login({ username: formData.username.trim(), password: formData.password })
    userStore.login({ token: result.token, user: result.user })
    message.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/'
    await router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <aside class="auth-aside">
      <div class="auth-brand">
        <span class="mark">K</span>
        <span>KB Platform</span>
      </div>

      <div class="auth-copy">
        <h1>把散落的文档<br />变成可以对话的知识</h1>
        <p>上传 PDF、Word、Markdown，系统自动解析、切片并向量化；提问时给出带引用出处的回答。</p>
        <ul class="auth-points">
          <li>自动解析与向量化，无需手工整理</li>
          <li>RAG 问答，答案可溯源到原文</li>
          <li>Agent 工具调用，直接查系统数据</li>
        </ul>
      </div>

      <div class="auth-foot">© 2026 KB Platform</div>
    </aside>

    <main class="auth-main">
      <div class="auth-form">
        <h2>欢迎回来</h2>
        <p class="auth-sub">登录后继续使用企业知识库</p>

        <n-form ref="formRef" :model="formData" :rules="rules" size="large" @keyup.enter="handleLogin">
          <n-form-item path="username" label="用户名">
            <n-input v-model:value="formData.username" placeholder="请输入用户名" :input-props="{ autocomplete: 'username' }" />
          </n-form-item>
          <n-form-item path="password" label="密码">
            <n-input
              v-model:value="formData.password"
              type="password"
              show-password-on="click"
              placeholder="请输入密码"
              :input-props="{ autocomplete: 'current-password' }"
            />
          </n-form-item>
          <n-button class="auth-submit" type="primary" size="large" :loading="loading" @click="handleLogin">
            登录
          </n-button>
        </n-form>

        <div class="auth-alt">
          还没有账号？<RouterLink to="/register">创建账号</RouterLink>
        </div>
      </div>
    </main>
  </div>
</template>
