import { del, get, post } from './request'

/** 论坛帖子 */
export interface Forum {
  id?: number
  title?: string
  content?: string
  authorId?: number
  deptId?: number
  topFlag?: number
  replyCount?: number
  viewCount?: number
  lastReplyAt?: string
  createTime?: string
}

/** 回复 */
export interface ForumReply {
  id?: number
  postId?: number
  content?: string
  authorId?: number
  createTime?: string
}

export function pageForum(params: Record<string, unknown>) {
  return get<{ total: number; rows: Forum[] }>('/oa/forum', params)
}

export function getForum(id: number) {
  return get<Forum>('/oa/forum/' + id)
}

export function forumReplies(id: number) {
  return get<ForumReply[]>('/oa/forum/' + id + '/replies')
}

export function createForum(data: Partial<Forum>) {
  return post<number>('/oa/forum', data)
}

export function replyForum(id: number, content: string) {
  return post<number>('/oa/forum/' + id + '/reply', { content })
}

export function removeForum(id: number) {
  return del<void>('/oa/forum/' + id)
}
