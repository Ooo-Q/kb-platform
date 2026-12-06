import { http } from './request'

export interface HealthInfo {
  status: string
  service: string
  version: string
  timestamp: string
}

/** 后端健康检查（经 Vite 代理转发到 8080） */
export function fetchHealth() {
  return http.get<HealthInfo>('/health')
}
