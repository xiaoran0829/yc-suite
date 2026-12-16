import { del, get, post, put } from './request'

/**
 * 系统管理（用户 / 角色 / 部门 / 菜单）。
 *
 * 字段与后端 `com.huisong.system` 的 DTO/实体对齐：
 *  - 列表走 `PageResult{total,rows}`；
 *  - 树走 `DeptNode/MenuNode`（children 递归）；
 *  - 均按 `request.ts` 的“已拆包”约定（拦截器已 return res.data）。
 */

export interface PageResult<T> {
  total: number
  pageNum: number
  pageSize: number
  rows: T[]
}

/* ============ 用户 ============ */

export interface SysUser {
  id?: number
  deptId?: number
  username?: string
  nickname?: string
  mobile?: string
  email?: string
  wecomUserId?: string
  /** 0停用 1正常 */
  status?: number
  createTime?: string
  updateTime?: string
}

/** 新增/编辑表单（与后端 UserForm 对齐；password 仅新增时传） */
export interface UserForm {
  deptId?: number
  username?: string
  nickname?: string
  password?: string
  mobile?: string
  email?: string
  wecomUserId?: string
  status?: number
  remark?: string
  roleIds?: number[]
}

export interface UserQuery {
  keyword?: string
  deptId?: number
  status?: number
  pageNum?: number
  pageSize?: number
}

export function pageUsers(params: UserQuery) {
  return get<PageResult<SysUser>>('/system/users', params)
}

export function getUser(id: number) {
  return get<SysUser>(`/system/users/${id}`)
}

export function createUser(data: UserForm) {
  return post<number>('/system/users', data)
}

export function updateUser(id: number, data: UserForm) {
  return put<void>(`/system/users/${id}`, data)
}

export function deleteUser(id: number) {
  return del<void>(`/system/users/${id}`)
}

/** 重置密码（改密专用接口，不复用编辑，避免越权改密） */
export function resetUserPassword(id: number, password: string) {
  return put<void>(`/system/users/${id}/password`, { password })
}

/** 启停：0停用 1正常 */
export function changeUserStatus(id: number, status: number) {
  return put<void>(`/system/users/${id}/status`, { status })
}

export function getUserRoleIds(id: number) {
  return get<number[]>(`/system/users/${id}/roles`)
}

/* ============ 角色 ============ */

export interface SysRole {
  id?: number
  roleName?: string
  roleKey?: string
  /** 1全部 2本部门 3本部门及以下 4本人 5自定义 */
  dataScope?: number
  sort?: number
  status?: number
  createTime?: string
}

export interface RoleForm {
  roleName?: string
  roleKey?: string
  dataScope?: number
  sort?: number
  status?: number
  /** 菜单 id 列表（为空数组表示清空授权；不传表示本次不改授权） */
  menuIds?: number[]
}

export interface RoleQuery {
  keyword?: string
  status?: number
  pageNum?: number
  pageSize?: number
}

export function pageRoles(params: RoleQuery) {
  return get<PageResult<SysRole>>('/system/roles', params)
}

export function createRole(data: RoleForm) {
  return post<number>('/system/roles', data)
}

export function updateRole(id: number, data: RoleForm) {
  return put<void>(`/system/roles/${id}`, data)
}

export function deleteRole(id: number) {
  return del<void>(`/system/roles/${id}`)
}

export function getRoleMenuIds(id: number) {
  return get<number[]>(`/system/roles/${id}/menus`)
}

export function assignRoleMenus(id: number, menuIds: number[]) {
  return put<void>(`/system/roles/${id}/menus`, { menuIds })
}

/* ============ 部门 ============ */

export interface DeptNode {
  id?: number
  parentId?: number
  deptName?: string
  leaderId?: number
  sort?: number
  status?: number
  children?: DeptNode[]
}

export function deptTree() {
  return get<DeptNode[]>('/system/depts/tree')
}

export function createDept(data: Partial<DeptNode>) {
  return post<number>('/system/depts', data)
}

export function updateDept(id: number, data: Partial<DeptNode>) {
  return put<void>(`/system/depts/${id}`, data)
}

export function deleteDept(id: number) {
  return del<void>(`/system/depts/${id}`)
}

/* ============ 菜单 ============ */

export interface MenuNode {
  id?: number
  parentId?: number
  menuName?: string
  path?: string
  component?: string
  perms?: string
  /** M目录 C菜单 F按钮 */
  menuType?: string
  visible?: number
  sort?: number
  children?: MenuNode[]
}

export function menuTree() {
  return get<MenuNode[]>('/system/menus/tree')
}

/** 当前用户可见菜单树（后端已按权限过滤，装/卸应用后 visible 会变） */
export function myMenus() {
  return get<MenuNode[]>('/system/menus/mine')
}

export function createMenu(data: Partial<MenuNode>) {
  return post<number>('/system/menus', data)
}

export function updateMenu(id: number, data: Partial<MenuNode>) {
  return put<void>(`/system/menus/${id}`, data)
}

export function deleteMenu(id: number) {
  return del<void>(`/system/menus/${id}`)
}

/* ============ 操作日志 ============ */

export interface OperLog {
  id?: number
  title?: string
  businessType?: string
  method?: string
  operId?: number
  operName?: string
  requestUrl?: string
  params?: string
  /** 0失败 1成功 */
  status?: number
  costMs?: number
  operTime?: string
}

export interface OperLogQuery {
  keyword?: string
  businessType?: string
  status?: number
  operName?: string
  startDate?: string
  endDate?: string
  pageNum?: number
  pageSize?: number
}

export function pageOperLogs(params: OperLogQuery) {
  return get<PageResult<OperLog>>('/system/logs', params)
}

/** 清理 beforeDays 天之前的日志，返回删除条数 */
export function cleanOperLogs(beforeDays = 90) {
  return del<number>(`/system/logs?beforeDays=${beforeDays}`)
}
