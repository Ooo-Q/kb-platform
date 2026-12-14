import axiosInstance, { http } from './request'
import type { ApiResult, PageResult } from '@/types/api'

export interface KbInfo {
  id: number
  name: string
  description?: string | null
  ownerId: number
  ownerName?: string | null
  /** 0=私有 1=公开 */
  isPublic: number
  docCount: number
  createTime: string
}

export interface CategoryNode {
  id: number
  name: string
  parentId: number
  sort: number
  children: CategoryNode[]
}

export interface TagInfo {
  id: number
  name: string
}

export interface DocInfo {
  id: number
  kbId: number
  kbName?: string | null
  categoryId?: number | null
  title: string
  fileName: string
  fileSize: number
  fileType: string
  /** 0=处理中 1=已完成 2=失败 */
  status: number
  chunkCount: number
  createBy: number
  createTime: string
  tags: string[]
  content?: string | null
  downloadUrl?: string | null
}

export interface KbSavePayload {
  name: string
  description?: string
  isPublic?: number
}

export interface CategorySavePayload {
  kbId?: number
  name: string
  parentId?: number
  sort?: number
}

export interface DocUpdatePayload {
  title: string
  categoryId?: number | null
  tagIds?: number[]
}

export const kbApi = {
  list: (query: { pageNum: number; pageSize: number; keyword?: string; mine?: boolean }) =>
    http.get<PageResult<KbInfo>>('/kb', { ...query }),
  detail: (id: number) => http.get<KbInfo>(`/kb/${id}`),
  create: (data: KbSavePayload) => http.post<KbInfo>('/kb', data),
  update: (id: number, data: KbSavePayload) => http.put<KbInfo>(`/kb/${id}`, data),
  remove: (id: number) => http.delete<void>(`/kb/${id}`)
}

export const categoryApi = {
  tree: (kbId: number) => http.get<CategoryNode[]>('/category', { kbId }),
  create: (data: CategorySavePayload) => http.post<CategoryNode>('/category', data),
  update: (id: number, data: CategorySavePayload) => http.put<CategoryNode>(`/category/${id}`, data),
  remove: (id: number) => http.delete<void>(`/category/${id}`)
}

export const tagApi = {
  list: () => http.get<TagInfo[]>('/tag'),
  create: (name: string) => http.post<TagInfo>('/tag', { name }),
  remove: (id: number) => http.delete<void>(`/tag/${id}`)
}

export const docApi = {
  list: (query: {
    pageNum: number
    pageSize: number
    kbId?: number
    categoryId?: number
    status?: number
    keyword?: string
    mine?: boolean
  }) => http.get<PageResult<DocInfo>>('/doc', { ...query }),
  detail: (id: number) => http.get<DocInfo>(`/doc/${id}`),
  update: (id: number, data: DocUpdatePayload) => http.put<DocInfo>(`/doc/${id}`, data),
  remove: (id: number) => http.delete<void>(`/doc/${id}`),
  search: (keyword: string) => http.get<DocInfo[]>('/doc/search', { keyword }),
  /** multipart 上传：file + kbId + categoryId + tags（逗号分隔） */
  upload: async (
    file: File,
    kbId: number,
    categoryId?: number | null,
    tags?: string,
    title?: string
  ): Promise<DocInfo> => {
    const form = new FormData()
    form.append('file', file)
    form.append('kbId', String(kbId))
    if (categoryId) {
      form.append('categoryId', String(categoryId))
    }
    if (tags) {
      form.append('tags', tags)
    }
    if (title) {
      form.append('title', title)
    }
    const response = await axiosInstance.post<ApiResult<DocInfo>>('/doc/upload', form)
    if (response.data.code !== 0) {
      throw new Error(response.data.message || '上传失败')
    }
    return response.data.data
  }
}
