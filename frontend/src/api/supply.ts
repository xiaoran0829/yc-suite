import { del, get, post } from './request'

/** 办公用品 */
export interface Supply {
  id?: number
  supplyNo?: string
  supplyName?: string
  /** OFFICE / CLEAN / IT / OTHER */
  category?: string
  spec?: string
  unit?: string
  qty?: number
  safeQty?: number
  price?: number
  location?: string
  status?: number
  lowStock?: boolean
}

/** 出入库记录 */
export interface SupplyRecord {
  id?: number
  supplyId?: number
  supplyName?: string
  action?: string
  qty?: number
  beforeQty?: number
  afterQty?: number
  userId?: number
  userName?: string
  recordDate?: string
  remark?: string
}

export function pageSupplies(params: Record<string, unknown>) {
  return get<{ total: number; rows: Supply[] }>('/oa/supplies', params)
}

export function saveSupply(data: Partial<Supply>) {
  return post<number>('/oa/supplies', data)
}

export function removeSupply(id: number) {
  return del<void>('/oa/supplies/' + id)
}

export function supplyIn(id: number, qty: number, remark?: string) {
  return post<void>('/oa/supplies/' + id + '/in', { qty, remark })
}

export function supplyOut(id: number, qty: number, userId?: number, remark?: string) {
  return post<void>('/oa/supplies/' + id + '/out', { qty, userId, remark })
}

export function supplyRecords(params: Record<string, unknown> = {}) {
  return get<SupplyRecord[]>('/oa/supplies/records', params)
}

export function lowStockSupplies() {
  return get<Supply[]>('/oa/supplies/low-stock')
}

export function supplyOverview() {
  return get<Record<string, any>>('/oa/supplies/overview')
}
