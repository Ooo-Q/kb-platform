<script setup lang="ts">
import { reactive, ref } from 'vue'
import { NButton, NForm, NFormItem, NInput } from 'naive-ui'
import type { FormInst, FormRules } from 'naive-ui'
import { useRouter } from 'vue-router'
import { authApi } from '@/api/auth'
import BrandMark from '@/components/BrandMark.vue'
import { message } from '@/utils/feedback'

const router = useRouter()
const formRef = ref<FormInst | null>(null)
const loading = ref(false)
const formData = reactive({ username: '', password: '', confirm: '', nickname: '', email: '' })

const rules: FormRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 20, message: '用户名长度 3-20 位', trigger: 'blur' }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度 6-32 位', trigger: 'blur' }
  ],
  confirm: [
    { required: true, message: '请再输入一次密码', trigger: 'blur' },
    {
      validator: (_rule: unknown, value: string) => value === formData.password,
      message: '两次输入的密码不一致',
      trigger: 'blur'
    }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }]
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
  loading.value = true
  try {
    await authApi.register({
      username: formData.username.trim(),
      password: formData.password,
      nickname: formData.nickname.trim(),
      email: formData.email.trim() || undefined
    })
    message.success('注册成功，请登录')
    await router.replace('/login')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth">
    <div class="auth-card">
      <div class="auth-brand">
        <BrandMark :size="26" />
        <span>KB Platform</span>
      </div>

      <h2>创建账号</h2>
      <p class="auth-sub">注册后默认是普通用户</p>

      <n-form ref="formRef" :model="formData" :rules="rules" size="large" @keyup.enter="submit">
        <n-form-item path="username" label="用户名">
          <n-input v-model:value="formData.username" placeholder="3-20 位，登录用" />
        </n-form-item>
        <n-form-item path="password" label="密码">
          <n-input v-model:value="formData.password" type="password" show-password-on="click" placeholder="至少 6 位" />
        </n-form-item>
        <n-form-item path="confirm" label="确认密码">
          <n-input v-model:value="formData.confirm" type="password" show-password-on="click" placeholder="再输一次" />
        </n-form-item>
        <n-form-item path="nickname" label="昵称">
          <n-input v-model:value="formData.nickname" placeholder="展示用" />
        </n-form-item>
        <n-form-item path="email" label="邮箱">
          <n-input v-model:value="formData.email" placeholder="可空" />
        </n-form-item>
        <n-button class="auth-submit" type="primary" size="large" :loading="loading" @click="submit">
          注册
        </n-button>
      </n-form>

      <div class="auth-alt">
        已有账号？<RouterLink to="/login">去登录</RouterLink>
      </div>
    </div>
  </div>
</template>
