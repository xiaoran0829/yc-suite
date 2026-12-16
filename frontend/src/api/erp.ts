import { del, get, post, put } from './request'

/** 物料主数据，字段与后端 ErpMaterial 对齐 */
export interface Material {
  id?: number
  materialNo?: string
  materialName?: string
  categoryId?: number
  spec?: string
  unit?: string
  safeStock?: number
  price?: number
  /** 0停用 1启用 */
  status?: number
  remark?: string
  createTime?: string
}

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

/** 物料分页 */
export function pageMaterials(params: Record<string, unknown>) {
  return get<PageResult<Material>>('/erp/items', params)
}

/** 新建物料（V1.2） */
export function createMaterial(data: Material) {
  return post<number>('/erp/items', data)
}

/** 编辑物料（V1.2） */
export function updateMaterial(id: number, data: Material) {
  return put<void>('/erp/items/' + id, data)
}

/** 删除物料（逻辑删除，V1.2） */
export function removeMaterial(id: number) {
  return del<void>('/erp/items/' + id)
}
