import { get, post } from './request'

/** 销售订单 */
export interface Sales {
  id?: number
  orderNo?: string
  customerId?: number
  totalAmount?: number
  /** 0草稿 1待出库 2部分出库 3已完成 4已取消 */
  status?: number
  orderDate?: string
  expectDate?: string
  createTime?: string
}

/** 销售明细 */
export interface SalesItem {
  id?: number
  salesId?: number
  materialId?: number
  qty?: number
  shippedQty?: number
  price?: number
  amount?: number
}

export function pageSales(params: Record<string, unknown>) {
  return get<{ total: number; rows: Sales[] }>('/erp/sales', params)
}

export function listSalesItems(id: number) {
  return get<SalesItem[]>('/erp/sales/' + id + '/items')
}

export function createSales(data: Record<string, unknown>) {
  return post<number>('/erp/sales', data)
}

export function submitSales(id: number) {
  return post<void>('/erp/sales/' + id + '/submit')
}

export function cancelSales(id: number) {
  return post<void>('/erp/sales/' + id + '/cancel')
}

/** 发货出库 */
export function shipSales(id: number, data: Record<string, unknown>) {
  return post<number>('/erp/sales/' + id + '/ship', data)
}
