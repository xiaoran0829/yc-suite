import { del, get, post } from './request'

/** 知识库分类 */
export interface KbCategory {
  id?: number
  parentId?: number
  catName: string
  catDesc?: string
  sort?: number
}

/** 知识库文档 */
export interface KbDoc {
  id?: number
  categoryId?: number
  categoryName?: string
  title?: string
  content?: string
  summary?: string
  tags?: string
  /** PUBLIC / DEPT / PRIVATE */
  scope?: string
  deptId?: number
  version?: number
  viewCount?: number
  authorId?: number
  authorName?: string
  status?: number
  updateTime?: string
}

export function kbCategories() {
  return get<KbCategory[]>('/oa/kb/categories')
}

export function saveKbCategory(data: Partial<KbCategory>) {
  return post<number>('/oa/kb/categories', data)
}

export function pageKbDocs(params: Record<string, unknown>) {
  return get<{ total: number; rows: KbDoc[] }>('/oa/kb', params)
}

export function getKbDoc(id: number) {
  return get<KbDoc>('/oa/kb/' + id)
}

export function saveKbDoc(data: Partial<KbDoc>) {
  return post<number>('/oa/kb', data)
}

export function removeKbDoc(id: number) {
  return del<void>('/oa/kb/' + id)
}
