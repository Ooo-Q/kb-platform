import { http } from './request'
import type { PageResult } from '@/types/api'

export interface AdminUser {
  id: number
  username: string
  nickname: string
  email?: string | null
  /** 0=禁用 1=正常 */
  status: number
  roles: string[]
  createTime: string
}

export interface AdminRole {
  id: number
  roleCode: string
  roleName: string
  createTime: string
}

export interface UserCreatePayload {
  username: string
  password: string
  nickname: string
  email?: string
  status?: number
  roleIds?: number[]
}

export interface UserUpdatePayload {
  username: string
  password?: string
  nickname: string
  email?: string
  status?: number
  roleIds?: number[]
}

export interface UserQuery {
  pageNum: number
  pageSize: number
  keyword?: string
}

/** 用户管理（仅 ADMIN） */
export const adminUserApi = {
  list: (query: UserQuery) => http.get<PageResult<AdminUser>>('/admin/users', { ...query }),
  create: (data: UserCreatePayload) => http.post<AdminUser>('/admin/users', data),
  update: (id: number, data: UserUpdatePayload) => http.put<AdminUser>(`/admin/users/${id}`, data),
  remove: (id: number) => http.delete<void>(`/admin/users/${id}`),
  updateStatus: (id: number, status: number) => http.put<void>(`/admin/users/${id}/status`, { status }),
  assignRoles: (id: number, roleIds: number[]) => http.put<void>(`/admin/users/${id}/roles`, { roleIds })
}

export interface RecentDoc {
  id: number
  title: string
  kbName: string
  status: number
  createTime: string
}

export interface RecentUser {
  id: number
  username: string
  nickname: string
  createTime: string
}

export interface AdminStats {
  userCount: number
  kbCount: number
  docCount: number
  qaCount: number
  processingDocs: number
  failedDocs: number
  recentDocs: RecentDoc[]
  recentUsers: RecentUser[]
}

/** 数据概览（仅 ADMIN） */
export const adminStatsApi = {
  get: () => http.get<AdminStats>('/admin/stats')
}

/** 角色列表（固定 ADMIN / USER，仅用于分配角色） */
export const adminRoleApi = {
  list: () => http.get<AdminRole[]>('/admin/roles')
}
