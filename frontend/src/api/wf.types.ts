/**
 * 流程定义（WfDefController）接口类型。
 *
 * 契约来源：P1 任务卡 `CEO-20261007-11` §④。后端未就绪时由 `wf.mock.ts` 顶。
 */

/** 定义状态：0 草稿 / 1 启用 / 2 停用（与库表 `yc_wf_def.status` 一致） */
export type WfDefStatus = 0 | 1 | 2

/** 定义行（列表/详情共用） */
export interface WfDef {
  id?: number
  /** 定义唯一键（同 key 多版本） */
  defKey: string
  /** 定义名称 */
  name: string
  /** 绑定业务类型：contract / oa_apply ... */
  bizType: string
  version: number
  status: WfDefStatus
  /** v1 兼容节点数组 JSON 字符串 */
  nodeJson?: string | null
  /** v2 图结构 JSON 字符串 */
  graphJson?: string | null
  remark?: string | null
  publishBy?: number | null
  publishTime?: string | null
  createTime?: string | null
  updateTime?: string | null
}

/**
 * 列表查询参数（前端对外模型：`bizType/page/size`）。
 *
 * 后端 `PageQuery` 用 `pageNum/pageSize` —— 由 `api/wf.ts#pageDefs` **单点映射**，
 * 组件与 mock 仍用本模型的 `page/size`。
 */
export interface WfDefQuery {
  bizType?: string
  /** 关键字：定义键/名称（后端 LIKE 匹配） */
  keyword?: string
  /** 状态过滤：0 草稿 / 1 启用 / 2 停用 */
  status?: WfDefStatus
  /** 页码（→ 后端 `pageNum`） */
  page?: number
  /** 每页条数（→ 后端 `pageSize`） */
  size?: number
}

/** 新建 / 保存草稿请求体（前端内部模型，字段名用 `name`） */
export interface WfDefSavePayload {
  defKey?: string
  bizType: string
  name: string
  nodeJson: string
  graphJson: string
  remark?: string | null
}

/**
 * 后端保存命令对象（`WfDefSaveCmd`）字段名。
 * 后端字段是 `defName`（映射 `def_name`），前端内部用 `name`，**在本文件一次映射**。
 */
export interface WfDefSaveCmd {
  defKey?: string
  defName: string
  bizType: string
  nodeJson: string
  graphJson: string
  remark?: string | null
}

/**
 * 后端定义视图（`WfDefVO`）：名称字段为 `defName`。
 * 列表/详情读回后由 `wf.ts` 归一化成 `WfDef`（`name`）。
 */
export interface WfDefVO extends Omit<WfDef, 'name'> {
  defName?: string
  /** 兼容后端可能同时返回 name 的情况 */
  name?: string
}

/** 版本快照 */
export interface WfDefVersion {
  version: number
  status: WfDefStatus
  publishBy?: number | null
  publishTime?: string | null
  updateTime?: string | null
  remark?: string | null
}

/** 校验结果 */
export interface WfValidateResult {
  valid: boolean
  errors: string[]
}

/** 选人下拉项（用户） */
export interface WfUserOption {
  id: number
  nickname?: string
  username?: string
  deptName?: string
}

/** 选人下拉项（角色） */
export interface WfRoleOption {
  id: number
  name: string
}
