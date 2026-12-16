import { get, post } from './request'

/** 考勤记录 */
export interface Attendance {
  id?: number
  userId?: number
  deptId?: number
  workDate?: string
  checkIn?: string
  checkOut?: string
  workMinutes?: number
  /** NORMAL/LATE/EARLY/ABSENT/LEAVE/TRAVEL */
  status?: string
  remark?: string
  userName?: string
  deptName?: string
}

export function todayAttendance() {
  return get<Attendance>('/oa/attendance/today')
}

export function checkIn(deptId?: number) {
  return post<Attendance>('/oa/attendance/check-in', deptId ? { deptId } : {})
}

export function checkOut() {
  return post<Attendance>('/oa/attendance/check-out')
}

export function pageAttendance(params: Record<string, unknown>) {
  return get<{ total: number; rows: Attendance[] }>('/oa/attendance', params)
}

export function attendanceStat(from: string, to: string, deptId?: number) {
  return get<any[]>('/oa/attendance/stat', { from, to, deptId })
}

export function fixAttendance(id: number, status: string, remark: string) {
  return post<void>('/oa/attendance/' + id + '/fix', { status, remark })
}
