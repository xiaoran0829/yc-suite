import { get, post } from './request'

/** 仓库 */
export interface Warehouse {
  id?: number
  whName?: string
  whCode?: string
  address?: string
  status?: number
}

/** 库存行 */
export interface StockRow {
  id?: number
  materialId?: number
  materialNo?: string
  materialName?: string
  spec?: string
  unit?: string
  warehouseId?: number
  warehouseName?: string
  batchNo?: string
  qty?: number
  safeStock?: number
  belowSafe?: boolean
}

/** 库存流水 */
export interface StockTxn {
  id?: number
  materialId?: number
  warehouseId?: number
  /** 1入库 2出库 3调拨入 4调拨出 5盘盈 6盘亏 */
  txnType?: number
  bizType?: string
  qty?: number
  beforeQty?: number
  afterQty?: number
  txnTime?: string
}

export function listWarehouses() {
  return get<Warehouse[]>('/erp/warehouses')
}

export function pageStock(params: Record<string, unknown>) {
  return get<{ total: number; rows: StockRow[] }>('/erp/stock', params)
}

export function stockIn(data: { materialId?: number; warehouseId?: number; qty?: number; batchNo?: string; remark?: string }) {
  return post<number>('/erp/stock/in', data)
}

export function listStockTxns(params: Record<string, unknown>) {
  return get<StockTxn[]>('/erp/stock/txns', params)
}

/** 手工出库（V1.2）：库存不足会被后端拒绝 */
export function stockOut(data: { materialId?: number; warehouseId?: number; qty?: number; batchNo?: string; remark?: string }) {
  return post<number>('/erp/stock/out', data)
}
