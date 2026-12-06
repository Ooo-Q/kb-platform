/** 后端统一响应体 */
export interface ApiResult<T> {
  code: number
  message: string
  data: T
}

/** 分页响应体：列表接口统一返回 { total, list } */
export interface PageResult<T> {
  total: number
  list: T[]
}
