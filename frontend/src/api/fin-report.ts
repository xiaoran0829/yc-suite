import { get } from './request'

/** 科目余额行 */
export interface TrialBalanceRow {
  code: string
  name: string
  category: string
  direction: string
  opening: number
  debit: number
  credit: number
  closing: number
}

/** 报表行 */
export interface ReportRow {
  name: string
  amount: number
  bold?: boolean
  ytdAmount?: number
}

/** 资产负债表 */
export interface BalanceSheet {
  period: string
  assets: ReportRow[]
  liabilities: ReportRow[]
  equity: ReportRow[]
  totals: {
    totalAssets: number
    totalLiabilities: number
    totalEquity: number
    totalLiabAndEquity: number
    balanced: boolean
  }
}

/** 利润表 */
export interface IncomeStatement {
  period: string
  items: ReportRow[]
  totals: Record<string, number>
}

export function trialBalance(period: string) {
  return get<TrialBalanceRow[]>('/fin/reports/trial-balance', { period })
}

export function balanceSheet(period: string) {
  return get<BalanceSheet>('/fin/reports/balance-sheet', { period })
}

export function incomeStatement(period: string) {
  return get<IncomeStatement>('/fin/reports/income-statement', { period })
}
/** 现金流量表分区 */
export interface CashSection {
  title: string
  inflow: number
  outflow: number
  net: number
  rows: { name: string; amount: number }[]
}

/** 现金流量表 */
export interface CashFlow {
  period: string
  operating: CashSection
  investing: CashSection
  financing: CashSection
  totals: { openingCash: number; netIncrease: number; closingCash: number }
}

/** 明细账行 */
export interface LedgerRow {
  voucherNo: string
  voucherDate: string
  summary: string
  debit: number | null
  credit: number | null
  balance: number
}

export function cashFlow(period: string) {
  return get<CashFlow>('/fin/reports/cash-flow', { period })
}

export function detailLedger(subjectCode: string, from: string, to: string) {
  return get<LedgerRow[]>('/fin/reports/detail-ledger', { subjectCode, from, to })
}

/** 总账行（按一级科目汇总） */
export interface GeneralLedgerRow {
  code: string
  name: string
  category: string
  opening: number
  debit: number
  credit: number
  closing: number
}

export function generalLedger(period: string) {
  return get<GeneralLedgerRow[]>('/fin/reports/general-ledger', { period })
}
