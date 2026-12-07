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
  username: [{ required: true, message: '请输入管理员账号', trigger: 'blur' }],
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
    if (!result.user.roles.includes('ADMIN')) {
      message.error('该账号不是管理员，无法进入后台')
      return
    }
    userStore.login({ token: result.token, user: result.user })
    message.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/admin/dashboard'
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
        <span>KB Platform · Admin</span>
      </div>

      <div class="auth-copy">
        <h1>管理后台</h1>
        <p>维护用户与角色、管理知识库与文档，查看平台运行数据。</p>
        <ul class="auth-points">
          <li>用户与角色权限管理</li>
          <li>知识库与文档集中管理</li>
          <li>数据概览与运行状态</li>
        </ul>
      </div>

      <div class="auth-foot">© 2026 KB Platform</div>
    </aside>

    <main class="auth-main">
      <div class="auth-form">
        <h2>管理员登录</h2>
        <p class="auth-sub">仅管理员可访问，普通用户请使用用户端登录</p>

        <n-form ref="formRef" :model="formData" :rules="rules" size="large" @keyup.enter="handleLogin">
          <n-form-item path="username" label="账号">
            <n-input v-model:value="formData.username" placeholder="请输入管理员账号" />
          </n-form-item>
          <n-form-item path="password" label="密码">
            <n-input
              v-model:value="formData.password"
              type="password"
              show-password-on="click"
              placeholder="请输入密码"
            />
          </n-form-item>
          <n-button class="auth-submit" type="primary" size="large" :loading="loading" @click="handleLogin">
            进入后台
          </n-button>
        </n-form>

        <div class="auth-alt">
          <RouterLink to="/login">返回用户端登录</RouterLink>
        </div>
      </div>
    </main>
  </div>
</template>
