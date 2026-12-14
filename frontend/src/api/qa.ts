import { http } from './request'
import type { PageResult } from '@/types/api'

export interface QaRef {
  docId: number
  title: string
  snippet: string
}

export interface QaRecord {
  id: number
  kbId?: number | null
  question: string
  answer?: string | null
  refs: QaRef[]
  createTime: string
}

/** AI 问答历史 */
export const qaApi = {
  records: (pageNum: number, pageSize: number) =>
    http.get<PageResult<QaRecord>>('/qa/records', { pageNum, pageSize }),
  remove: (id: number) => http.delete<void>(`/qa/records/${id}`)
}
