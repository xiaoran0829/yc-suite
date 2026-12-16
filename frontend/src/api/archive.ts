import { del, get, post } from './request'

/** 案卷 */
export interface Archive {
  id?: number
  archiveNo?: string
  title?: string
  /** WS 文书 / KJ 科技 / CW 财务 / RS 人事 / GC 工程 / QT 其他 */
  category?: string
  year?: number
  /** PERM / D30 / D10 */
  keepPeriod?: string
  secrecy?: string
  deptId?: number
  keeperId?: number
  itemCount?: number
  location?: string
  remark?: string
  /** 1 在库 0 已销毁 2 已移交 */
  status?: number
  borrowed?: number
}

/** 卷内文件 */
export interface ArchiveItem {
  id?: number
  archiveId?: number
  itemNo?: number
  title?: string
  docDate?: string
  pageCount?: number
  attachUrl?: string
}

/** 借阅记录 */
export interface ArchiveBorrow {
  id?: number
  archiveId?: number
  archiveTitle?: string
  archiveNo?: string
  borrowerId?: number
  borrowDate?: string
  dueDate?: string
  returnDate?: string
  reason?: string
  /** 0 借出 1 已归还 2 逾期 */
  status?: number
}

export function pageArchives(params: Record<string, unknown>) {
  return get<{ total: number; rows: Archive[] }>('/oa/archives', params)
}

export function getArchive(id: number) {
  return get<Archive>('/oa/archives/' + id)
}

export function archiveItems(id: number) {
  return get<ArchiveItem[]>('/oa/archives/' + id + '/items')
}

export function saveArchive(data: { archive: Partial<Archive>; items?: Partial<ArchiveItem>[] }) {
  return post<number>('/oa/archives', data)
}

export function removeArchive(id: number) {
  return del<void>('/oa/archives/' + id)
}

export function borrowArchive(id: number, days: number, reason: string) {
  return post<number>('/oa/archives/' + id + '/borrow', { days, reason })
}

export function returnArchive(borrowId: number) {
  return post<void>('/oa/archives/borrows/' + borrowId + '/return')
}

export function listBorrows(params: Record<string, unknown> = {}) {
  return get<ArchiveBorrow[]>('/oa/archives/borrows', params)
}

export function overdueBorrows() {
  return get<ArchiveBorrow[]>('/oa/archives/borrows/overdue')
}

export function destroyArchive(id: number, reason: string) {
  return post<void>('/oa/archives/' + id + '/destroy', { reason })
}
