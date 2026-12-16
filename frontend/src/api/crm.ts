import { del, get, post, put } from './request'

/** 客户，字段与后端 CrmCustomer 对齐 */
export interface Customer {
  id?: number
  customerNo?: string
  customerName: string
  industry?: string
  level?: number
  source?: string
  ownerId?: number
  deptId?: number
  inSea?: number
  seaInTime?: string
  lastFollow?: string
  createTime?: string
}

/** 商机，stage 走漏斗 0~5，-1 输单 */
export interface Opportunity {
  id?: number
  oppNo?: string
  oppName: string
  customerId?: number
  amount?: number
  stage?: number
  winRate?: number
  expectDate?: string
  ownerId?: number
  createTime?: string
}

/** 跟进记录 */
export interface Follow {
  id?: number
  bizType?: string
  bizId?: number
  followType?: number
  content?: string
  nextTime?: string
  createTime?: string
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

/** 客户 */
export function pageCustomers(params: Record<string, unknown>) {
  return get<PageResult<Customer>>('/crm/customers', params)
}

export function getCustomer(id: number) {
  return get<Customer>(`/crm/customers/${id}`)
}

export function createCustomer(data: Partial<Customer>) {
  return post<number>('/crm/customers', data)
}

export function updateCustomer(id: number, data: Partial<Customer>) {
  return put<void>(`/crm/customers/${id}`, data)
}

export function deleteCustomer(id: number) {
  return del<void>(`/crm/customers/${id}`)
}

/** 退回公海 */
export function customerToSea(id: number) {
  return post<void>(`/crm/customers/${id}/to-sea`)
}

/** 公海领取，不传 assigneeId 表示自己领 */
export function claimCustomer(id: number, assigneeId?: number) {
  return post<void>(`/crm/customers/${id}/claim`, { assigneeId })
}

/** 主管分配 */
export function assignCustomer(id: number, ownerId: number) {
  return post<void>(`/crm/customers/${id}/assign`, { ownerId })
}

/** 商机 */
export function pageOpportunities(params: Record<string, unknown>) {
  return get<PageResult<Opportunity>>('/crm/opportunities', params)
}

export function createOpportunity(data: Partial<Opportunity>) {
  return post<number>('/crm/opportunities', data)
}

export function updateOpportunity(id: number, data: Partial<Opportunity>) {
  return put<void>(`/crm/opportunities/${id}`, data)
}

export function changeOppStage(id: number, stage: number, winRate?: number) {
  return post<void>(`/crm/opportunities/${id}/stage`, { stage, winRate })
}

export function deleteOpportunity(id: number) {
  return del<void>(`/crm/opportunities/${id}`)
}

/** 跟进记录 */
export function pageFollows(params: Record<string, unknown>) {
  return get<PageResult<Follow>>('/crm/follows', params)
}

export function addFollow(data: Partial<Follow>) {
  return post<number>('/crm/follows', data)
}
