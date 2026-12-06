import axios from 'axios'
import type { AxiosError, AxiosRequestConfig } from 'axios'
import { createDiscreteApi } from 'naive-ui'
import { pinia } from '@/stores'
import { useUserStore } from '@/stores/user'
import type { ApiResult } from '@/types/api'

// createDiscreteApi：在组件之外（拦截器里）也能弹出消息提示
const { message } = createDiscreteApi(['message'])

const instance = axios.create({
  baseURL: '/api',
  timeout: 30000
})

// 请求拦截：统一加 token
instance.interceptors.request.use((config) => {
  const userStore = useUserStore(pinia)
  if (userStore.token) {
    config.headers.set('Authorization', `Bearer ${userStore.token}`)
  }
  return config
})

// 响应拦截：统一把 HTTP 错误翻成中文提示；401 直接清登录态
instance.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiResult<unknown>>) => {
    const status = error.response?.status
    const serverMessage = error.response?.data?.message

    if (status === 401) {
      useUserStore(pinia).logout()
      message.error(serverMessage ?? '登录已过期，请重新登录')
      return Promise.reject(error)
    }

    let text = serverMessage ?? '请求失败，请稍后重试'
    if (!error.response) {
      text = '连不上后端服务，请确认后端已启动（http://localhost:8080）'
    } else if (status === 403) {
      text = serverMessage ?? '没有操作权限'
    } else if (status === 500) {
      text = serverMessage ?? '服务器开小差了，请稍后再试'
    }
    message.error(text)
    return Promise.reject(error)
  }
)

/** 发请求并拆开 Result：成功返回 data，失败抛错（错误提示已在拦截器里弹过） */
async function requestData<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await instance.request<ApiResult<T>>(config)
  const body = response.data
  if (body.code !== 0) {
    message.error(body.message || '请求失败')
    throw new Error(body.message || '请求失败')
  }
  return body.data
}

export const http = {
  get: <T>(url: string, params?: Record<string, unknown>) => requestData<T>({ url, method: 'GET', params }),
  post: <T>(url: string, data?: unknown) => requestData<T>({ url, method: 'POST', data }),
  put: <T>(url: string, data?: unknown) => requestData<T>({ url, method: 'PUT', data }),
  delete: <T>(url: string, params?: Record<string, unknown>) => requestData<T>({ url, method: 'DELETE', params })
}

export default instance
