import { http } from './request'
import type { UserInfo } from '@/stores/user'

export interface LoginPayload {
  username: string
  password: string
}

export interface RegisterPayload {
  username: string
  password: string
  nickname: string
  email?: string
}

export interface LoginResult {
  token: string
  user: UserInfo
}

/**
 * 认证授权接口（后端 /api/auth/**）。
 * 单 token：登录写入，登出只清前端 token，服务端无黑名单。
 */
export const authApi = {
  login: (payload: LoginPayload) => http.post<LoginResult>('/auth/login', payload),
  register: (payload: RegisterPayload) => http.post<UserInfo>('/auth/register', payload),
  logout: () => http.post<void>('/auth/logout'),
  me: () => http.get<UserInfo>('/auth/me'),
  updateProfile: (payload: { username: string; nickname: string; email?: string }) =>
    http.put<UserInfo>('/auth/me', payload),
  changePassword: (payload: { oldPassword: string; newPassword: string }) =>
    http.put<void>('/auth/password', payload)
}
