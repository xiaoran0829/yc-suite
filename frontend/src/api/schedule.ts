import { del, get, post } from './request'

/** 日程 */
export interface Schedule {
  id?: number
  title?: string
  content?: string
  startTime?: string
  endTime?: string
  allDay?: number
  location?: string
  ownerId?: number
  deptId?: number
  /** PRIVATE / DEPT / PUBLIC */
  scope?: string
  remindMin?: number
  color?: string
}

export function rangeSchedules(from: string, to: string) {
  return get<Schedule[]>('/oa/schedules', { from, to })
}

export function daySchedules(date: string) {
  return get<Schedule[]>('/oa/schedules/day', { date })
}

export function saveSchedule(data: Partial<Schedule>) {
  return post<number>('/oa/schedules', data)
}

export function removeSchedule(id: number) {
  return del<void>('/oa/schedules/' + id)
}
