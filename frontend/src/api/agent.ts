import { http } from './request'
import type { PageResult } from '@/types/api'

export interface AgentToolCall {
  name: string
  result: string
}

export interface AgentRecord {
  id: number
  question: string
  answer?: string | null
  tools: AgentToolCall[]
  createTime: string
}

/** 智能助手历史 */
export const agentApi = {
  records: (pageNum: number, pageSize: number) =>
    http.get<PageResult<AgentRecord>>('/agent/records', { pageNum, pageSize }),
  remove: (id: number) => http.delete<void>(`/agent/records/${id}`)
}
