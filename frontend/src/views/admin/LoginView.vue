<script setup lang="ts">
import { reactive, ref } from 'vue'
import { NButton, NCard, NForm, NFormItem, NInput, NText } from 'naive-ui'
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

const formData = reactive({
  username: 'admin',
  password: ''
})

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
    const result = await authApi.login({ username: formData.username, password: formData.password })
    userStore.login({ token: result.token, user: result.user })
    if (!result.user.roles.includes('ADMIN')) {
      userStore.logout()
      message.error('该账号不是管理员，无法进入后台')
      return
    }
    message.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/admin/dashboard'
    await router.replace(redirect)
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <n-card class="login-card" :bordered="false">
      <div class="login-title">
        <span class="logo">KB</span>
        <div>
          <h2>管理后台</h2>
          <n-text depth="3">企业知识库平台 · 仅管理员可登录</n-text>
        </div>
      </div>

      <n-form ref="formRef" :model="formData" :rules="rules" size="large" @keyup.enter="handleLogin">
        <n-form-item path="username" label="用户名">
          <n-input v-model:value="formData.username" placeholder="请输入用户名" />
        </n-form-item>
        <n-form-item path="password" label="密码">
          <n-input
            v-model:value="formData.password"
            type="password"
            show-password-on="click"
            placeholder="请输入密码"
          />
        </n-form-item>
        <n-button type="primary" block :loading="loading" @click="handleLogin">登录</n-button>
      </n-form>

      <n-text depth="3" class="login-tip">默认管理员：admin / admin123（首次启动由 Flyway 初始化）</n-text>
    </n-card>
  </div>
</template>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  align-items: center;
  justify-content: center;
  padding: 20px;
  background: linear-gradient(135deg, #eef4ff, #f7f9fc);
}

.login-card {
  width: 380px;
  border-radius: 16px;
  box-shadow: 0 10px 40px rgba(15, 23, 42, 0.08);
}

.login-title {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 20px;
}

.login-title h2 {
  margin: 0;
  font-size: 20px;
}

.logo {
  display: inline-flex;
  height: 42px;
  width: 42px;
  align-items: center;
  justify-content: center;
  border-radius: 12px;
  background: #2080f0;
  color: #fff;
  font-weight: 700;
}

.login-tip {
  display: block;
  margin-top: 16px;
  font-size: 12px;
  text-align: center;
}
</style>
