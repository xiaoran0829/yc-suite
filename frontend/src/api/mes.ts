import { del, get, post, put } from './request'

/** 生产工单，字段与后端 MesWorkorder 对齐 */
export interface Workorder {
  id?: number
  woNo?: string
  materialId?: number
  planQty?: number
  doneQty?: number
  ngQty?: number
  /** 已入库数量（完工入库后累加） */
  stockInQty?: number
  /** 0待生产 1生产中 2完工 3关闭 */
  status?: number
  planStart?: string
  planEnd?: string
  workshop?: string
  createTime?: string
}

export interface WorkorderPage {
  total: number
  pageNum: number
  pageSize: number
  rows: Workorder[]
}

/** 工单分页 */
export function pageWorkorders(params: Record<string, unknown>) {
  return get<WorkorderPage>('/mes/orders', params)
}

/** 新建工单（V1.2） */
export function createWorkorder(data: Workorder) {
  return post<number>('/mes/orders', data)
}

/** 编辑工单（V1.2；完成数不通过这里改） */
export function updateWorkorder(id: number, data: Workorder) {
  return put<void>('/mes/orders/' + id, data)
}

/** 报工（V1.2）：累加完成数与不良数 */
export function reportWorkorder(id: number, doneQty: number, ngQty: number) {
  return post<void>('/mes/orders/' + id + '/report', { doneQty, ngQty })
}

/** 完工入库（把已完工未入库的数量入到仓库） */
export function stockInWorkorder(id: number, warehouseId: number, batchNo?: string) {
  return post<number>('/mes/orders/' + id + '/stock-in', { warehouseId, batchNo })
}

/** 删除工单（有报工记录的会被后端拒绝） */
export function removeWorkorder(id: number) {
  return del<void>('/mes/orders/' + id)
}
