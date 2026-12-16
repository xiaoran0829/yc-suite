import { get, post } from './request'

/** 待办/已办条目，对应后端 WfTaskVO（任务字段 + 实例标题等） */
export interface WfTask {
  id?: number
  instanceId?: number
  nodeName?: string
  assigneeId?: number
  status?: number
  action?: string
  opinion?: string
  handleTime?: string
  dueTime?: string
  createTime?: string
  title?: string
  bizType?: string
  bizId?: number
  instanceStatus?: number
  startBy?: number
  startTime?: string
}

/** 转办选人下拉项，对应后端 UserOption（只读，不含手机号/邮箱等敏感信息） */
export interface UserOption {
  id: number
  nickname?: string
  username?: string
  deptId?: number
  deptName?: string
}

/** 部门下拉项，对应后端 DeptOption（扁平列表，前端按 parentId 自行组树） */
export interface DeptOption {
  id: number
  name?: string
  parentId?: number
}

/** 流转记录 */
export interface WfRecord {
  id?: number
  instanceId?: number
  taskId?: number
  nodeName?: string
  operatorId?: number
  action?: string
  opinion?: string
  recordTime?: string
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

export function pageTodo(params: Record<string, unknown>) {
  return get<PageResult<WfTask>>('/wf/tasks/todo', params)
}

export function todoCounts() {
  return get<Record<string, number>>('/wf/tasks/todo/counts')
}
export function pageDone(params: Record<string, unknown>) {
  return get<PageResult<WfTask>>('/wf/tasks/done', params)
}

export function listRecords(instanceId: number) {
  return get<WfRecord[]>(`/wf/tasks/instances/${instanceId}/records`)
}

export function approveTask(id: number, opinion?: string) {
  return post<void>(`/wf/tasks/${id}/approve`, { opinion })
}

export function rejectTask(id: number, opinion?: string) {
  return post<void>(`/wf/tasks/${id}/reject`, { opinion })
}

/**
 * 批量审批：每条独立事务，一条失败不影响其余。
 * 返回 { success: 成功条数, failed: [{ id, reason }] }
 */
export function batchHandleTasks(ids: number[], action: 'agree' | 'reject', opinion?: string) {
  return post<{ success: number; failed: Array<{ id: number; reason: string }> }>(
    '/wf/tasks/batch',
    { ids, action, opinion }
  )
}

export function transferTask(id: number, assigneeId: number, opinion?: string) {
  return post<void>(`/wf/tasks/${id}/transfer`, { assigneeId, opinion })
}

/** 转办选人：按姓名/账号远程模糊搜索（deptId 可选，缺省后端按当前登录人部门收敛） */
export function userOptions(keyword?: string, deptId?: number) {
  return get<UserOption[]>('/wf/users/options', { keyword, deptId })
}

/** 部门下拉（扁平列表） */
export function deptOptions() {
  return get<DeptOption[]>('/wf/depts')
}

export function revokeInstance(instanceId: number) {
  return post<void>(`/wf/tasks/instances/${instanceId}/revoke`)
}
