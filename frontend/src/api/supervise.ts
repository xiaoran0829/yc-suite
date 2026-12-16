import { get, post } from './request'

/** 督办事项 */
export interface Supervise {
  id?: number
  spNo?: string
  title?: string
  /** MEETING / LEADER / DOC / CHECK / OTHER */
  source?: string
  sourceRef?: string
  content?: string
  deptId?: number
  ownerId?: number
  ownerName?: string
  issuerId?: number
  startDate?: string
  dueDate?: string
  finishDate?: string
  /** HIGH / NORMAL */
  priority?: string
  progress?: number
  /** 0 待办 1 进行中 2 已办结 3 已超期 4 已取消 */
  status?: number
  urgeCount?: number
  lastUrgeAt?: string
  result?: string
  overdue?: boolean
}

/** 流转记录 */
export interface SuperviseLog {
  id?: number
  spId?: number
  action?: string
  content?: string
  operatorId?: number
  createTime?: string
}

export function pageSupervise(params: Record<string, unknown>) {
  return get<{ total: number; rows: Supervise[] }>('/oa/supervise', params)
}

export function getSupervise(id: number) {
  return get<Supervise>('/oa/supervise/' + id)
}

export function superviseLogs(id: number) {
  return get<SuperviseLog[]>('/oa/supervise/' + id + '/logs')
}

export function createSupervise(data: Partial<Supervise>) {
  return post<number>('/oa/supervise', data)
}

export function updateProgress(id: number, progress: number, note?: string) {
  return post<void>('/oa/supervise/' + id + '/progress', { progress, note })
}

export function urgeSupervise(id: number, note?: string) {
  return post<void>('/oa/supervise/' + id + '/urge', { note })
}

export function finishSupervise(id: number, result: string) {
  return post<void>('/oa/supervise/' + id + '/finish', { result })
}

export function cancelSupervise(id: number, reason?: string) {
  return post<void>('/oa/supervise/' + id + '/cancel', { reason })
}

export function superviseOverview() {
  return get<Record<string, number>>('/oa/supervise/overview')
}
