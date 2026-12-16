import { get, post } from './request'

/** 配置项 */
export interface SysConfig {
  id?: number
  configKey: string
  configValue: string
  configGroup?: string
  isPublic?: number
  sort?: number
  remark?: string
}

/** 公开配置（登录前可读） */
export function publicConfig() {
  return get<Record<string, string>>('/sys/config/public')
}

/** 全部配置（管理端） */
export function listConfig(group?: string) {
  return get<SysConfig[]>('/sys/config', group ? { group } : {})
}

/** 批量保存 */
export function saveConfig(values: Record<string, string>) {
  return post<void>('/sys/config', values)
}
