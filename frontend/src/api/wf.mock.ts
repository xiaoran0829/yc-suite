/**
 * 流程定义 **本地 mock**（后端未就绪时顶用；联调设 `VITE_WF_USE_MOCK=false` 切换真接口）。
 *
 * - 数据落 `localStorage`，刷新/预览可留存；`resetWfMock()` 一键恢复种子数据。
 * - 行为尽量贴合契约：分页、版本递增、发布置 status=1。
 * - 纯前端桩，**不含任何真实密钥/账号**。
 */
import type { PageResult } from './workflow'
import type {
  WfDef,
  WfDefQuery,
  WfDefSavePayload,
  WfDefStatus,
  WfDefVersion,
  WfRoleOption,
  WfUserOption,
  WfValidateResult
} from './wf.types'
import {
  endNode,
  newApproveNode,
  nodesFromDefContent,
  startNode,
  toGraphV2,
  toNodeJsonV1,
  type WfNode
} from '@/utils/wfGraph'

const STORAGE_KEY = 'yc_wf_defs_mock_v1'

interface MockDefRecord extends WfDef {
  versions: WfDefVersion[]
}

interface MockDb {
  seq: number
  defs: MockDefRecord[]
}

let cache: MockDb | null = null

function nowStr(): string {
  return new Date().toISOString().slice(0, 19).replace('T', ' ')
}

function load(): MockDb {
  if (cache) return cache
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as MockDb
      if (parsed && Array.isArray(parsed.defs)) {
        cache = parsed
        return cache
      }
    }
  } catch {
    /* 存储不可用/脏数据 → 重建种子 */
  }
  cache = { seq: 100, defs: seed() }
  save()
  return cache
}

function save() {
  try {
    if (cache) localStorage.setItem(STORAGE_KEY, JSON.stringify(cache))
  } catch {
    /* ignore quota / privacy mode */
  }
}

/** 用节点数组生成 v1+v2 内容字符串 */
function contentOf(nodes: WfNode[]): { nodeJson: string; graphJson: string } {
  return {
    nodeJson: JSON.stringify(toNodeJsonV1(nodes)),
    graphJson: JSON.stringify(toGraphV2(nodes))
  }
}

function nodesWithAssignees(list: Array<[string, 'user' | 'role', number]>): WfNode[] {
  const approves = list.map(([name, type, value]) => {
    const n = newApproveNode(name)
    n.assignee = { type, value }
    return n
  })
  // 串成一条链（否则种子数据打开设计器就是「从 start 不可达」一堆红）
  const nodes = [startNode(), ...approves, endNode()]
  for (let i = 0; i < nodes.length - 1; i++) nodes[i].next = nodes[i + 1].key
  return nodes
}

/** 种子数据：3 条定义（含 1 草稿） */
function seed(): MockDefRecord[] {
  const contract = contentOf(nodesWithAssignees([
    ['部门负责人审批', 'user', 2],
    ['财务复核', 'role', 2]
  ]))
  const purchase = contentOf(nodesWithAssignees([['采购主管审批', 'role', 1]]))
  const oa = contentOf(nodesWithAssignees([['直属上级审批', 'user', 3]]))

  return [
    {
      id: 1,
      defKey: 'contract_approve',
      name: '合同审批流程',
      bizType: 'contract',
      version: 2,
      status: 1,
      nodeJson: contract.nodeJson,
      graphJson: contract.graphJson,
      publishBy: 1,
      publishTime: '2026-10-06 10:30:00',
      createTime: '2026-10-01 09:00:00',
      updateTime: '2026-10-06 10:30:00',
      remark: 'P1 线性版',
      versions: [
        { version: 2, status: 1, publishBy: 1, publishTime: '2026-10-06 10:30:00', remark: 'P1 线性版' },
        { version: 1, status: 2, publishBy: 1, publishTime: '2026-10-02 15:00:00', remark: '初版' }
      ]
    },
    {
      id: 2,
      defKey: 'purchase_approve',
      name: '采购审批流程',
      bizType: 'purchase',
      version: 1,
      status: 1,
      nodeJson: purchase.nodeJson,
      graphJson: purchase.graphJson,
      publishBy: 1,
      publishTime: '2026-10-05 11:00:00',
      createTime: '2026-10-05 10:00:00',
      updateTime: '2026-10-05 11:00:00',
      remark: '',
      versions: [{ version: 1, status: 1, publishBy: 1, publishTime: '2026-10-05 11:00:00', remark: '' }]
    },
    {
      id: 3,
      defKey: 'oa_apply_approve',
      name: 'OA 请假审批流程',
      bizType: 'oa_apply',
      version: 1,
      status: 0,
      nodeJson: oa.nodeJson,
      graphJson: oa.graphJson,
      createTime: '2026-10-07 09:20:00',
      updateTime: '2026-10-07 09:20:00',
      remark: '草稿待发布',
      versions: []
    }
  ]
}

/** 恢复种子数据（预览演示/复现用） */
export function resetWfMock() {
  cache = { seq: 100, defs: seed() }
  save()
}

const delay = (ms = 160) => new Promise((r) => setTimeout(r, ms))

function find(defKey: string): MockDefRecord | undefined {
  return load().defs.find((d) => d.defKey === defKey)
}

function clone<T>(v: T): T {
  return JSON.parse(JSON.stringify(v)) as T
}

/** 分页查询 */
export async function pageDefs(query: WfDefQuery = {}): Promise<PageResult<WfDef>> {
  await delay()
  const db = load()
  const bizType = (query.bizType || '').trim()
  const page = query.page && query.page > 0 ? query.page : 1
  const size = query.size && query.size > 0 ? query.size : 10
  const kw = (query.keyword || '').trim().toLowerCase()
  const filtered = db.defs
    .filter((d) => !bizType || d.bizType === bizType)
    .filter((d) => query.status === undefined || d.status === query.status)
    .filter(
      (d) => !kw || d.defKey.toLowerCase().includes(kw) || (d.name || '').toLowerCase().includes(kw)
    )
    .sort((a, b) => (b.updateTime || '').localeCompare(a.updateTime || ''))
  const start = (page - 1) * size
  return {
    total: filtered.length,
    pageNum: page,
    pageSize: size,
    rows: clone(filtered.slice(start, start + size))
  }
}

/** 取定义（最新草稿/版本内容） */
export async function getDef(defKey: string): Promise<WfDef> {
  await delay()
  const d = find(defKey)
  if (!d) throw new Error(`流程定义不存在：${defKey}`)
  return clone(d)
}

/** 新建（defKey 唯一） */
export async function createDef(payload: WfDefSavePayload): Promise<WfDef> {
  await delay()
  const db = load()
  const defKey = (payload.defKey || '').trim()
  if (!defKey) throw new Error('defKey 不能为空')
  if (find(defKey)) throw new Error(`defKey 已存在：${defKey}`)
  db.seq += 1
  const record: MockDefRecord = {
    id: db.seq,
    defKey,
    name: payload.name,
    bizType: payload.bizType,
    version: 1,
    status: 0,
    nodeJson: payload.nodeJson,
    graphJson: payload.graphJson,
    createTime: nowStr(),
    updateTime: nowStr(),
    remark: '',
    versions: []
  }
  db.defs.push(record)
  save()
  return clone(record)
}

/** 保存草稿（写 node_json + graph_json） */
export async function updateDef(defKey: string, payload: WfDefSavePayload): Promise<WfDef> {
  await delay()
  const d = find(defKey)
  if (!d) throw new Error(`流程定义不存在：${defKey}`)
  d.name = payload.name
  d.bizType = payload.bizType
  d.nodeJson = payload.nodeJson
  d.graphJson = payload.graphJson
  d.updateTime = nowStr()
  save()
  return clone(d)
}

/** 发布：status=1，version+1，写版本快照 */
export async function publishDef(defKey: string): Promise<WfDef> {
  await delay()
  const d = find(defKey)
  if (!d) throw new Error(`流程定义不存在：${defKey}`)
  const nextVersion = d.versions.length ? Math.max(...d.versions.map((v) => v.version)) + 1 : d.version + 1
  d.version = nextVersion
  d.status = 1
  d.publishBy = 1
  d.publishTime = nowStr()
  d.updateTime = d.publishTime
  d.versions.push({ version: nextVersion, status: 1, publishBy: 1, publishTime: d.publishTime, remark: d.remark || '' })
  save()
  return clone(d)
}

/** 删除定义（mock 为直接移除；后端真接口待确认，见 wf.ts 注释） */
export async function deleteDef(defKey: string): Promise<void> {
  await delay()
  const db = load()
  const idx = db.defs.findIndex((d) => d.defKey === defKey)
  if (idx < 0) throw new Error(`流程定义不存在：${defKey}`)
  db.defs.splice(idx, 1)
  save()
}

/** 版本列表（倒序） */
export async function listDefVersions(defKey: string): Promise<WfDefVersion[]> {
  await delay()
  const d = find(defKey)
  if (!d) throw new Error(`流程定义不存在：${defKey}`)
  return clone([...d.versions].sort((a, b) => b.version - a.version))
}

/** 校验：必有 start/end、≥1 审批节点、审批节点须有名称与处理人 */
export async function validateDef(defKey: string): Promise<WfValidateResult> {
  await delay()
  const d = find(defKey)
  if (!d) throw new Error(`流程定义不存在：${defKey}`)
  const nodes = nodesFromDefContent(d)
  const errors: string[] = []
  const starts = nodes.filter((n) => n.type === 'start')
  const ends = nodes.filter((n) => n.type === 'end')
  const approves = nodes.filter((n) => n.type === 'approve')
  if (starts.length !== 1) errors.push('必须且只能有 1 个开始节点')
  if (ends.length !== 1) errors.push('必须且只能有 1 个结束节点')
  if (nodes[0]?.type !== 'start') errors.push('开始节点必须在首位')
  if (nodes[nodes.length - 1]?.type !== 'end') errors.push('结束节点必须在末位')
  if (approves.length < 1) errors.push('至少需要 1 个审批节点')
  approves.forEach((n, i) => {
    if (!n.name || !n.name.trim()) errors.push(`第 ${i + 1} 个审批节点名称为空`)
    if (!n.assignee) errors.push(`审批节点「${n.name || i + 1}」未配置处理人`)
  })
  return { valid: errors.length === 0, errors }
}

// ---------------- 选人下拉（mock） ----------------

const MOCK_USERS: WfUserOption[] = [
  { id: 1, nickname: '管理员', username: 'admin', deptName: '信息技术部' },
  { id: 2, nickname: '老周', username: 'laozhou', deptName: '信息技术部' },
  { id: 3, nickname: '李经理', username: 'lijx', deptName: '销售部' },
  { id: 4, nickname: '王会计', username: 'wangkj', deptName: '财务部' },
  { id: 5, nickname: '张主管', username: 'zhangzg', deptName: '采购部' }
]

const MOCK_ROLES: WfRoleOption[] = [
  { id: 1, name: '部门负责人' },
  { id: 2, name: '财务' },
  { id: 3, name: '总经理' },
  { id: 4, name: '管理员' }
]

export async function userOptions(keyword?: string): Promise<WfUserOption[]> {
  await delay(120)
  const kw = (keyword || '').trim()
  if (!kw) return clone(MOCK_USERS)
  return clone(
    MOCK_USERS.filter((u) => (u.nickname || '').includes(kw) || (u.username || '').includes(kw))
  )
}

export async function roleOptions(keyword?: string): Promise<WfRoleOption[]> {
  await delay(120)
  const kw = (keyword || '').trim()
  if (!kw) return clone(MOCK_ROLES)
  return clone(MOCK_ROLES.filter((r) => r.name.includes(kw)))
}

/** 便于详情页展示处理人名称 */
export function mockDict() {
  const users: Record<number, string> = {}
  const roles: Record<number, string> = {}
  MOCK_USERS.forEach((u) => (users[u.id] = u.nickname || u.username || `#${u.id}`))
  MOCK_ROLES.forEach((r) => (roles[r.id] = r.name))
  return { users, roles }
}

export { MOCK_USERS, MOCK_ROLES }
export type { WfDefStatus }
