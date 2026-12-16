import { del, get, post, put } from './request'

/** 会计科目 */
export interface FinAccount {
  id?: number
  accountCode?: string
  accountName?: string
  parentCode?: string
  level?: number
  /** ASSET/LIABILITY/EQUITY/COST/PROFIT */
  category?: string
  /** DEBIT / CREDIT */
  direction?: string
  isDetail?: number
  isCash?: number
  isBank?: number
  auxTypes?: string
  status?: number
}

/** 凭证分录 */
export interface FinVoucherItem {
  id?: number
  voucherId?: number
  lineNo?: number
  summary?: string
  subjectCode?: string
  subjectName?: string
  /** D 借 / C 贷 */
  direction?: string
  amount?: number
  auxDeptId?: number
}

/** 凭证 */
export interface FinVoucher {
  id?: number
  voucherNo?: string
  period?: string
  voucherDate?: string
  voucherType?: string
  source?: string
  bizType?: string
  bizNo?: string
  summary?: string
  totalDebit?: number
  totalCredit?: number
  attachCount?: number
  /** 0草稿 1已审核 2已记账 3已作废 */
  status?: number
  items?: FinVoucherItem[]
}

export function listAccounts(category?: string) {
  return get<FinAccount[]>('/fin/accounts', category ? { category } : {})
}

export function detailAccounts(category?: string) {
  return get<FinAccount[]>('/fin/accounts/detail', category ? { category } : {})
}

export function createAccount(data: Partial<FinAccount>) {
  return post<number>('/fin/accounts', data)
}

export function updateAccount(data: Partial<FinAccount>) {
  return put<void>('/fin/accounts', data)
}

export function removeAccount(id: number) {
  return del<void>('/fin/accounts/' + id)
}

export function pageVouchers(params: Record<string, unknown>) {
  return get<{ total: number; rows: FinVoucher[] }>('/fin/vouchers', params)
}

export function getVoucher(id: number) {
  return get<FinVoucher>('/fin/vouchers/' + id)
}

export function saveVoucher(data: Partial<FinVoucher>) {
  return post<number>('/fin/vouchers', data)
}

export function auditVoucher(id: number) {
  return post<void>('/fin/vouchers/' + id + '/audit')
}

export function postVoucher(id: number) {
  return post<void>('/fin/vouchers/' + id + '/post')
}

export function reverseVoucher(id: number) {
  return post<number>('/fin/vouchers/' + id + '/reverse')
}

export function removeVoucher(id: number) {
  return del<void>('/fin/vouchers/' + id)
}

export function listPeriods() {
  return get<{ period: string; closed: boolean }[]>('/fin/vouchers/periods')
}
