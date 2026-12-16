import { del, get, post } from './request'

/** 与 request.ts 的 baseURL 保持一致 */
const API_BASE = '/api/v1'

/** 附件元数据 */
export interface Attachment {
  id?: number
  fileName?: string
  fileSize?: number
  mimeType?: string
  bizType?: string
  bizId?: number
  createBy?: number
  createTime?: string
}

export function listAttachments(bizType: string, bizId: number) {
  // 用 POST：GET 经 nginx→frp 转发会被 301 到绝对地址，https 下被浏览器拦掉
  return post<Attachment[]>('/sys/attachments/query', { bizType, bizId })
}

export function uploadAttachment(file: File, bizType?: string, bizId?: number) {
  const form = new FormData()
  form.append('file', file)
  if (bizType) form.append('bizType', bizType)
  if (bizId) form.append('bizId', String(bizId))
  return post<Attachment>('/sys/attachments/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export function removeAttachment(id: number) {
  return del<void>('/sys/attachments/' + id)
}

/**
 * 取预览用的 blob URL。
 *
 * 预览接口要登录态，img/iframe 带不了 Authorization 头，
 * 所以用 fetch 拿 blob 再转 objectURL；用完必须 revoke，否则内存泄漏。
 */
export async function fetchPreviewUrl(id: number): Promise<string> {
  const token = localStorage.getItem('yc_token') || ''
  const resp = await fetch(API_BASE + '/sys/attachments/' + id + '/preview', {
    headers: { Authorization: 'Bearer ' + token }
  })
  if (!resp.ok) {
    throw new Error('预览失败：' + resp.status)
  }
  const blob = await resp.blob()
  return URL.createObjectURL(blob)
}

/** 下载（带登录态） */
export async function fetchDownload(id: number, fileName: string) {
  const token = localStorage.getItem('yc_token') || ''
  const resp = await fetch(API_BASE + '/sys/attachments/' + id + '/download', {
    headers: { Authorization: 'Bearer ' + token }
  })
  if (!resp.ok) {
    throw new Error('下载失败：' + resp.status)
  }
  const blob = await resp.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = fileName || 'attachment'
  a.click()
  URL.revokeObjectURL(url)
}
