import { del, get, post } from './request'

/** 固定资产 */
export interface Asset {
  id?: number
  assetNo?: string
  assetName?: string
  /** EQ / IT / FURN / VEH / OTHER */
  category?: string
  spec?: string
  purchaseDate?: string
  originalValue?: number
  residualRate?: number
  usefulMonths?: number
  deptId?: number
  keeperId?: number
  keeperName?: string
  location?: string
  /** 0 在库 1 在用 2 维修中 3 已报废 4 已调拨 */
  status?: number
  remark?: string
  accumulatedDepreciation?: number
  netValue?: number
  monthDepreciation?: number
}

/** 资产变动 */
export interface AssetChange {
  id?: number
  assetId?: number
  action?: string
  fromDeptId?: number
  toDeptId?: number
  fromUserId?: number
  toUserId?: number
  changeDate?: string
  amount?: number
  remark?: string
  operatorId?: number
}

export function pageAssets(params: Record<string, unknown>) {
  return get<{ total: number; rows: Asset[] }>('/oa/assets', params)
}

export function getAsset(id: number) {
  return get<Asset>('/oa/assets/' + id)
}

export function assetChanges(id: number) {
  return get<AssetChange[]>('/oa/assets/' + id + '/changes')
}

export function saveAsset(data: Partial<Asset>) {
  return post<number>('/oa/assets', data)
}

export function removeAsset(id: number) {
  return del<void>('/oa/assets/' + id)
}

export function receiveAsset(id: number, deptId?: number, userId?: number, remark?: string) {
  return post<void>('/oa/assets/' + id + '/receive', { deptId, userId, remark })
}

export function returnAsset(id: number) {
  return post<void>('/oa/assets/' + id + '/return')
}

export function transferAsset(id: number, toDeptId?: number, toUserId?: number, remark?: string) {
  return post<void>('/oa/assets/' + id + '/transfer', { toDeptId, toUserId, remark })
}

export function repairAsset(id: number, start: boolean, amount?: number, remark?: string) {
  return post<void>('/oa/assets/' + id + '/repair', { start, amount, remark })
}

export function scrapAsset(id: number, residualValue?: number, remark?: string) {
  return post<void>('/oa/assets/' + id + '/scrap', { residualValue, remark })
}

export function assetOverview() {
  return get<Record<string, any>>('/oa/assets/overview')
}
