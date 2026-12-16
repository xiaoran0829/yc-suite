import { get, post } from './request'

/** 公文 */
export interface Doc {
  id?: number
  docNo?: string
  docType?: string
  title?: string
  /** PUBLIC / INTERNAL / SECRET */
  secrecy?: string
  /** NORMAL / URGENT / FLASH */
  urgency?: string
  drafterId?: number
  deptId?: number
  mainTo?: string
  copyTo?: string
  content?: string
  attachUrl?: string
  /** 0拟稿 1核稿 2待签发 3已签发 4已分发 5已归档 6已退回 */
  status?: number
  checkerId?: number
  signerId?: number
  checkTime?: string
  signTime?: string
  issueTime?: string
  archiveDate?: string
  backReason?: string
  drafterName?: string
  createTime?: string
}

export function pageDocs(params: Record<string, unknown>) {
  return get<{ total: number; rows: Doc[] }>('/oa/docs', params)
}

export function getDoc(id: number) {
  return get<Doc>('/oa/docs/' + id)
}

export function saveDoc(data: Partial<Doc>) {
  return post<number>('/oa/docs', data)
}

export function submitDoc(id: number) {
  return post<void>('/oa/docs/' + id + '/submit')
}

export function checkDoc(id: number) {
  return post<void>('/oa/docs/' + id + '/check')
}

export function signDoc(id: number) {
  return post<void>('/oa/docs/' + id + '/sign')
}

export function issueDoc(id: number) {
  return post<void>('/oa/docs/' + id + '/issue')
}

export function archiveDoc(id: number) {
  return post<void>('/oa/docs/' + id + '/archive')
}

export function backDoc(id: number, reason: string) {
  return post<void>('/oa/docs/' + id + '/back', { reason })
}
