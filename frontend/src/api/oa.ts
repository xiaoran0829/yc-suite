import { del, get, post, put } from './request'

/** 公告，字段与后端 OaNotice 对齐 */
export interface Notice {
  id?: number
  title: string
  content?: string
  noticeType?: number
  deptScope?: string
  status?: number
  publishBy?: number
  publishTime?: string
  createTime?: string
}

/** OA 申请单 */
export interface Apply {
  id?: number
  applyNo?: string
  bizType: string
  title: string
  formJson?: string
  applicantId?: number
  deptId?: number
  status?: number
  instanceId?: number
  applyTime?: string
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

// ---------- 公告 ----------

export function pageNotices(params: Record<string, unknown>) {
  return get<PageResult<Notice>>('/oa/notices', params)
}

export function getNotice(id: number) {
  return get<Notice>(`/oa/notices/${id}`)
}

export function createNotice(data: Notice) {
  return post<number>('/oa/notices', data)
}

export function updateNotice(id: number, data: Notice) {
  return put<void>(`/oa/notices/${id}`, data)
}

export function publishNotice(id: number) {
  return post<void>(`/oa/notices/${id}/publish`)
}

export function revokeNotice(id: number) {
  return post<void>(`/oa/notices/${id}/revoke`)
}

export function deleteNotice(id: number) {
  return del<void>(`/oa/notices/${id}`)
}

export function getNoticeReadCount(id: number) {
  return get<number>(`/oa/notices/${id}/read-count`)
}

// ---------- 申请单（审批中心） ----------

export function pageApplies(params: Record<string, unknown>) {
  return get<PageResult<Apply>>('/oa/applies', params)
}

export function getApply(id: number) {
  return get<Apply>(`/oa/applies/${id}`)
}

export function createApply(data: Apply) {
  return post<number>('/oa/applies', data)
}

export function updateApply(id: number, data: Apply) {
  return put<void>(`/oa/applies/${id}`, data)
}

export function submitApply(id: number, flowKey = 'oa_apply_common') {
  return post<void>(`/oa/applies/${id}/submit`, { flowKey })
}

export function revokeApply(id: number) {
  return post<void>(`/oa/applies/${id}/revoke`)
}

export function deleteApply(id: number) {
  return del<void>(`/oa/applies/${id}`)
}
