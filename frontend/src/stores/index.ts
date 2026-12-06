import { createPinia } from 'pinia'

// 单独导出实例：axios 拦截器等非组件环境里也要能拿到同一个 pinia
export const pinia = createPinia()
