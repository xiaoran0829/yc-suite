import { get, post } from './request'

/** 应用 */
export interface SysApp {
  id?: number
  appKey: string
  appName: string
  appDesc?: string
  icon?: string
  color?: string
  /** office 协同 / biz 业务 / ops 运维 / sys 系统 */
  category?: string
  /** INTERNAL 内置 / EXTERNAL 外部 */
  appType?: string
  version?: string
  author?: string
  entryUrl?: string
  required?: number
  installCount?: number
  viewCount?: number
  installed?: boolean
  route?: string
}

export function listApps(params: Record<string, unknown> = {}) {
  return get<SysApp[]>('/sys/apps', params)
}

/** 工作台应用库：已装应用 + 各自可见入口（后端按 yc_app × yc_sys_menu 组装） */
export interface MyAppMenu {
  id: number
  name: string
  path?: string
  component?: string
  perms?: string
}
export interface MyApp {
  appKey: string
  appName: string
  appDesc?: string
  icon?: string
  color?: string
  category?: string
  appType?: string
  entryUrl?: string
  basePath?: string
  menus: MyAppMenu[]
}

export function myApps() {
  return get<MyApp[]>('/sys/apps/mine')
}

export function installedApps() {
  return get<SysApp[]>('/sys/apps/installed')
}

export function installApp(appKey: string) {
  return post<void>('/sys/apps/' + appKey + '/install')
}

export function uninstallApp(appKey: string) {
  return post<void>('/sys/apps/' + appKey + '/uninstall')
}
