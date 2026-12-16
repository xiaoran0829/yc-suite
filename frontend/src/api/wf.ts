/**
 * 流程定义 API（`WfDefController`，P1 任务卡 §④ 契约）。
 *
 * 后端未就绪：默认走本地 mock（`wf.mock.ts`）；联调时设 `.env.local`：
 *   VITE_WF_USE_MOCK=false
 * 即切真实 `/api/v1/wf/defs*` 接口，**调用点无需改动**。
 *
 * 字段名与端点已按后端实况对齐（技术主管评审 2026-10-07）：
 *  1) 保存命令用 `defName`（映射 `def_name`），读回也是 `defName` —— 在 `toCmd/toVO` **一处**映射，页面仍用 `name`。
 *  2) 角色下拉用**现役** `GET /system/roles`（`system.ts#pageRoles`），**不新增端点**。
 *  3) 后端无 `DELETE /wf/defs/{defKey}`（「停用」= 发新版自动降级旧版）——P1 **不暴露删除入口**，
 *     `deleteDef` 保留供 P2 接线，**不为它加后端写接口**。
 */
import { get, post, put } from './request'
import type { PageResult } from './workflow'
import { pageRoles } from './system'
import * as mock from './wf.mock'
import type {
  WfDef,
  WfDefQuery,
  WfDefSaveCmd,
  WfDefSavePayload,
  WfDefVO,
  WfDefVersion,
  WfRoleOption,
  WfUserOption,
  WfValidateResult
} from './wf.types'

export type * from './wf.types'

/** 当前是否走 mock（用于页面提示） */
export const WF_USING_MOCK: boolean = import.meta.env.VITE_WF_USE_MOCK === 'true'

/** 前端模型 → 后端命令（`name` → `defName`） */
function toCmd(p: WfDefSavePayload): WfDefSaveCmd {
  return {
    defKey: p.defKey,
    defName: p.name,
    bizType: p.bizType,
    nodeJson: p.nodeJson,
    graphJson: p.graphJson,
    remark: p.remark
  }
}

/** 后端视图 → 前端模型（`defName` → `name`） */
function toVO(w: WfDefVO): WfDef {
  return { ...w, name: w.defName ?? w.name ?? '' }
}

/** 写接口返回体不确定时：能拿到定义对象就用，否则回读一次（保证版本/状态最新） */
async function refreshed(defKey: string, r: unknown): Promise<WfDef> {
  if (r && typeof r === 'object' && (r as WfDefVO).defKey) return toVO(r as WfDefVO)
  return getDef(defKey)
}

/** 恢复 mock 种子数据（仅 mock 模式有意义） */
export function resetWfMock(): void {
  mock.resetWfMock()
}

/** 处理人名称字典（列表/详情展示用；真实模式下由后端返回名称字段，此处仅作兜底） */
export function wfDict() {
  return mock.mockDict()
}

/** 分页查询定义 */
export function pageDefs(params: WfDefQuery): Promise<PageResult<WfDef>> {
  if (WF_USING_MOCK) return mock.pageDefs(params)
  // 后端 `PageQuery` 用 pageNum/pageSize（非 page/size）——单点映射，页面模型与组件不变。
  const q = {
    bizType: params.bizType,
    status: params.status,
    keyword: params.keyword?.trim() || undefined,
    pageNum: params.page,
    pageSize: params.size
  }
  return get<PageResult<WfDefVO>>('/wf/defs', q).then((res) => ({
    ...res,
    rows: (res.rows || []).map(toVO)
  }))
}

/** 取定义（最新草稿/内容） */
export function getDef(defKey: string): Promise<WfDef> {
  if (WF_USING_MOCK) return mock.getDef(defKey)
  return get<WfDefVO>(`/wf/defs/${encodeURIComponent(defKey)}`).then(toVO)
}

/** 新建定义 */
export async function createDef(payload: WfDefSavePayload): Promise<WfDef> {
  if (WF_USING_MOCK) return mock.createDef(payload)
  const r = await post<unknown>('/wf/defs', toCmd(payload))
  return refreshed(payload.defKey || '', r)
}

/** 保存草稿（双写 node_json + graph_json） */
export async function updateDef(defKey: string, payload: WfDefSavePayload): Promise<WfDef> {
  if (WF_USING_MOCK) return mock.updateDef(defKey, payload)
  const r = await put<unknown>(`/wf/defs/${encodeURIComponent(defKey)}`, toCmd(payload))
  return refreshed(defKey, r)
}

/** 发布（后端置 status=1、version+1；旧版自动降级） */
export async function publishDef(defKey: string): Promise<WfDef> {
  if (WF_USING_MOCK) return mock.publishDef(defKey)
  const r = await post<unknown>(`/wf/defs/${encodeURIComponent(defKey)}/publish`)
  return refreshed(defKey, r)
}

/**
 * 删除定义 —— **P1 不暴露入口**（后端无 DELETE 端点）。
 * 保留供 P2 接线；真实模式下若被调用会命中不存在的端点，故调用点已下线。
 */
export function deleteDef(defKey: string): Promise<void> {
  if (WF_USING_MOCK) return mock.deleteDef(defKey)
  return Promise.reject(new Error('后端未提供删除端点（P2 接线）: ' + defKey))
}

/** 版本列表 */
export function listDefVersions(defKey: string): Promise<WfDefVersion[]> {
  if (WF_USING_MOCK) return mock.listDefVersions(defKey)
  return get<WfDefVersion[]>(`/wf/defs/${encodeURIComponent(defKey)}/versions`)
}

/** 校验（发布前调用） */
export function validateDef(defKey: string): Promise<WfValidateResult> {
  if (WF_USING_MOCK) return mock.validateDef(defKey)
  return post<WfValidateResult>(`/wf/defs/${encodeURIComponent(defKey)}/validate`)
}

/** 选人：用户下拉 */
export function wfUserOptions(keyword?: string): Promise<WfUserOption[]> {
  if (WF_USING_MOCK) return mock.userOptions(keyword)
  return get<WfUserOption[]>('/wf/users/options', { keyword })
}

/**
 * 选人：角色下拉。
 * 后端**无** `/wf/roles/options`；改用**现役** `GET /system/roles`（`system.ts#pageRoles`），
 * 归一化成 `{id,name}`（`roleName` 优先，退化 `roleKey`）。
 */
export function wfRoleOptions(keyword?: string): Promise<WfRoleOption[]> {
  if (WF_USING_MOCK) return mock.roleOptions(keyword)
  return pageRoles({ keyword, pageNum: 1, pageSize: 200 }).then((res) =>
    (res.rows || []).map((r) => ({ id: r.id as number, name: r.roleName || r.roleKey || `#${r.id}` }))
  )
}

/** 业务类型选项（列表过滤 / 新建） */
export const BIZ_TYPE_OPTIONS = [
  { label: '合同', value: 'contract' },
  { label: 'OA 审批', value: 'oa_apply' },
  { label: '采购', value: 'purchase' },
  { label: '销售', value: 'sale' },
  { label: '其他', value: 'other' }
] as const

export function bizTypeText(v?: string): string {
  return BIZ_TYPE_OPTIONS.find((b) => b.value === v)?.label ?? (v || '-')
}
