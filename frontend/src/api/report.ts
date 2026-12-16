import { del, get, post } from './request'

/** 采购对账行 */
export interface PurchaseSummaryRow {
  supplierId?: number
  supplierName?: string
  docCount?: number
  totalAmount?: number
  receivedAmount?: number
  pendingAmount?: number
}

/** 库存周转行 */
export interface StockTurnoverRow {
  materialId?: number
  materialNo?: string
  materialName?: string
  unit?: string
  stockQty?: number
  outQty?: number
  inQty?: number
  dailyOut?: number
  turnoverDays?: number | null
  belowSafe?: boolean
}

export function purchaseSummary(params: Record<string, unknown>) {
  return get<PurchaseSummaryRow[]>('/erp/reports/purchase-summary', params)
}

export function stockTurnover(days: number) {
  return get<StockTurnoverRow[]>('/erp/reports/stock-turnover', { days })
}

/** 应收/应付行 */
export interface FinanceRow {
  partyId?: number
  partyName?: string
  docCount?: number
  totalAmount?: number
  settledAmount?: number
  openAmount?: number
  doneCount?: number
  /** 已收/已付金额（来自收付款登记） */
  paidAmount?: number
  /** 实收/实付余额 = 应收(应付) − 已收(已付) */
  actualOpenAmount?: number
}

export function receivable(params: Record<string, unknown>) {
  return get<FinanceRow[]>('/erp/reports/receivable', params)
}

export function payable(params: Record<string, unknown>) {
  return get<FinanceRow[]>('/erp/reports/payable', params)
}

/** 收付款记录 */
export interface ErpPayment {
  id?: number
  payNo?: string
  /** RECEIVE 收款 / PAY 付款 */
  payType?: string
  partyId?: number
  amount?: number
  payDate?: string
  method?: string
  reference?: string
  remark?: string
}

export function pagePayments(params: Record<string, unknown>) {
  return get<{ total: number; rows: ErpPayment[] }>('/erp/payments', params)
}

export function createPayment(data: Partial<ErpPayment>) {
  return post<number>('/erp/payments', data)
}

export function removePayment(id: number) {
  return del<void>('/erp/payments/' + id)
}
