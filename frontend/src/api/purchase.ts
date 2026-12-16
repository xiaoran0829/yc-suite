import { get, post } from './request'

/** 供应商 */
export interface Supplier {
  id?: number
  supplierNo?: string
  supplierName?: string
  contact?: string
  mobile?: string
  status?: number
}

/** 采购单 */
export interface Purchase {
  id?: number
  orderNo?: string
  supplierId?: number
  totalAmount?: number
  /** 0草稿 1待收货 2部分收货 3已完成 4已取消 */
  status?: number
  orderDate?: string
  expectDate?: string
  createTime?: string
}

/** 采购明细行 */
export interface PurchaseItem {
  id?: number
  purchaseId?: number
  materialId?: number
  qty?: number
  receivedQty?: number
  price?: number
  amount?: number
}

export interface PurchasePage {
  total: number
  rows: Purchase[]
}

export function listSuppliers() {
  return get<Supplier[]>('/erp/suppliers')
}

export function pagePurchases(params: Record<string, unknown>) {
  return get<PurchasePage>('/erp/purchases', params)
}

export function listPurchaseItems(id: number) {
  return get<PurchaseItem[]>('/erp/purchases/' + id + '/items')
}

export function createPurchase(data: Record<string, unknown>) {
  return post<number>('/erp/purchases', data)
}

export function submitPurchase(id: number) {
  return post<void>('/erp/purchases/' + id + '/submit')
}

export function cancelPurchase(id: number) {
  return post<void>('/erp/purchases/' + id + '/cancel')
}

export function receivePurchase(id: number, data: Record<string, unknown>) {
  return post<number>('/erp/purchases/' + id + '/receive', data)
}
