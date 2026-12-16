import { del, get, post } from './request'

/** 值班安排 */
export interface Duty {
  id?: number
  dutyDate?: string
  /** DAY 白班 / NIGHT 夜班 / FULL 全天 */
  shift?: string
  userId?: number
  userName?: string
  leaderId?: number
  leaderName?: string
  phone?: string
  deptId?: number
  /** 0 待值班 1 值班中 2 已完成 3 已换班 */
  status?: number
  handover?: string
}

/** 值班日志 */
export interface DutyLog {
  id?: number
  dutyId?: number
  logDate?: string
  logTime?: string
  /** NORMAL / EVENT / HANDOVER / PATROL */
  logType?: string
  content?: string
  handlerId?: number
  result?: string
}

export function pageDuties(params: Record<string, unknown>) {
  return get<{ total: number; rows: Duty[] }>('/oa/duties', params)
}

export function myDuties() {
  return get<Duty[]>('/oa/duties/mine')
}

export function saveDuty(data: Partial<Duty>) {
  return post<number>('/oa/duties', data)
}

export function swapDuty(id: number, newUserId: number) {
  return post<void>('/oa/duties/' + id + '/swap', { newUserId })
}

export function handoverDuty(id: number, handover: string) {
  return post<void>('/oa/duties/' + id + '/handover', { handover })
}

export function removeDuty(id: number) {
  return del<void>('/oa/duties/' + id)
}

export function listDutyLogs(params: Record<string, unknown>) {
  return get<DutyLog[]>('/oa/duties/logs', params)
}

export function addDutyLog(data: Partial<DutyLog>) {
  return post<number>('/oa/duties/logs', data)
}

export function dutyStat(from: string, to: string) {
  return get<any[]>('/oa/duties/stat', { from, to })
}
