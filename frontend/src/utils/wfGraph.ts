/**
 * 流程定义内容模型：v1 `node_json` ↔ v2 `graph_json` 互转（M2 六类型版）。
 *
 * ## 两个真相源
 * - **`next` + `condition.branches/default` 是唯一真相源**（后端 `WfDefValidator` 的
 *   连通性/环检测、引擎 `advance` 全走它）。
 * - `edges` 是**派生**视图（后端只校验 `from/to` 引用完整性，不参与任何图算法）。
 *   ⇒ 画布连线必须写回 `next`/`branches`，再由本文件 `deriveEdges()` 反向生成 `edges`。
 *   否则会出现「画布看着连通、后端报不可达」。
 *
 * ## 锚点 key 铁律
 * `start`/`end` 的 key **必须是字面量 `"start"`/`"end"`**：后端 `WfDefValidator` 的
 * 可达性 BFS 起点硬编码 `GraphNode.START_KEY/END_KEY`，不是"type=start 那个节点"。
 * 给锚点生成 `start_xxx` 式 key 会让全图节点被判「从 start 不可达」。
 *
 * ## v1 双写边界（DoD8）
 * 只有**纯线性 approve**（start → approve… → end）才写完整 v1；
 * 含 `condition`/`countersign`/`cc` 时 v1 **降级**：`countersign → approve`（保 name/assignee），
 * `condition`/`cc` 不入 v1，并在返回体标 `v1Compat: 'degraded'` + `v1Skipped`。
 * 后端 `validateNodeJson` 要求 v1 **至少 1 个节点** ⇒ 零审批节点的图须由调用方拦截。
 *
 * @see backend/.../service/WfDefValidator.java（校验口径以代码为准）
 */

// ---------------------------------------------------------------- 常量

/** 六类节点（与后端 `GraphNode.NODE_TYPES` 逐字一致） */
export type WfNodeType = 'start' | 'approve' | 'countersign' | 'condition' | 'cc' | 'end'

export const WF_NODE_TYPES: readonly WfNodeType[] = [
  'start',
  'approve',
  'countersign',
  'condition',
  'cc',
  'end'
] as const

/**
 * 节点类型在**模型层**的取值：白名单 6 类 + 外部写入的未知字符串。
 *
 * 未知类型**绝不允许**被改写成 `approve`（CEO 硬规则①：禁降级）：
 * 读取时原样保留 → `validateGraph` 报 R9「类型非法」→ 设计器**拒绝加载**并显式报错。
 */
export type WfNodeTypeAny = WfNodeType | (string & {})

/** 是否六类白名单之一 */
export function isKnownNodeType(t: unknown): t is WfNodeType {
  return typeof t === 'string' && (WF_NODE_TYPES as readonly string[]).includes(t)
}

/** 节点类型展示元数据（画布配色/图标/中文名） */
export const NODE_TYPE_META: Record<
  WfNodeType,
  { label: string; short: string; color: string; bg: string; border: string }
> = {
  start: { label: '开始', short: '开', color: '#1f8f4e', bg: '#eaf7f0', border: '#7bcaa3' },
  approve: { label: '审批', short: '审', color: '#1d5fd0', bg: '#eef4ff', border: '#8fb4f5' },
  countersign: { label: '会签', short: '签', color: '#7a3fbf', bg: '#f4eeff', border: '#c3a6ee' },
  condition: { label: '条件分支', short: '条', color: '#b06a00', bg: '#fff6e5', border: '#f0c480' },
  cc: { label: '抄送', short: '抄', color: '#0d7a86', bg: '#e8f7f9', border: '#86cfd8' },
  end: { label: '结束', short: '终', color: '#b42318', bg: '#fdecea', border: '#f0a9a2' }
}

/** 未知类型的兜底样式（灰、标「未知类型」；**不是** approve 的外观） */
export const UNKNOWN_NODE_META = {
  label: '未知类型',
  short: '?',
  color: '#5b6472',
  bg: '#f2f3f5',
  border: '#c6cbd4'
} as const

/** 按类型取展示元数据；未知类型走灰色兜底，不伪装成审批 */
export function nodeMeta(type: string) {
  return isKnownNodeType(type) ? NODE_TYPE_META[type] : UNKNOWN_NODE_META
}

/**
 * 处理人类型 —— **与后端 `GraphNode.ASSIGNEE_TYPES` 对齐的 6 类**。
 *
 * 6 类全部视为**合法类型**（读取/回写/校验均按 6 类判定），否则历史或外部写入的
 * `superior`/`form` 图会在前端被判非法、存不回去（等于丢数据）。
 * 但**下拉仍只展示 4 类**（本期引擎未实现 superior/form 解析），见 `WF_ASSIGNEE_TYPES_UI`。
 */
export type WfAssigneeType = 'user' | 'role' | 'dept_leader' | 'dept' | 'superior' | 'form'

/** 全量白名单：校验/序列化用，6 类（同后端 `GraphNode.ASSIGNEE_TYPES`） */
export const WF_ASSIGNEE_TYPES: readonly WfAssigneeType[] = [
  'user',
  'role',
  'dept_leader',
  'dept',
  'superior',
  'form'
] as const

/** 可选型列表：UI 下拉用，仅本期已支持的 4 类 */
export const WF_ASSIGNEE_TYPES_UI: readonly WfAssigneeType[] = [
  'user',
  'role',
  'dept_leader',
  'dept'
] as const

/** 已入白名单但本期不生效的类型（仅回显旧数据用） */
export const WF_ASSIGNEE_TYPES_PENDING: readonly WfAssigneeType[] = ['superior', 'form'] as const

export const ASSIGNEE_TYPE_LABEL: Record<WfAssigneeType, string> = {
  user: '指定用户',
  role: '指定角色',
  dept_leader: '部门负责人',
  dept: '指定部门',
  superior: '上级',
  form: '表单字段'
}

/** 类型标签（未知类型原样回显，不静默改写） */
export function assigneeTypeLabel(t: string): string {
  return (ASSIGNEE_TYPE_LABEL as Record<string, string>)[t] ?? t
}

/** `user`/`role` 必须给 value；org 类允许 null（M1 口径） */
export function assigneeNeedsValue(t: WfAssigneeType): boolean {
  return t === 'user' || t === 'role'
}

/** 会签模式（与后端 `CounterSignConverger.MODES` 一致） */
export type WfCounterSignMode = 'all' | 'any' | 'ratio'
export const WF_COUNTERSIGN_MODES: readonly WfCounterSignMode[] = ['all', 'any', 'ratio'] as const
export const COUNTERSIGN_MODE_LABEL: Record<WfCounterSignMode, string> = {
  all: '全部同意',
  any: '任一同意',
  ratio: '按比例通过'
}

/** 固定的起止锚点 key —— 必须与后端 `GraphNode.START_KEY/END_KEY` 同字面量 */
export const START_KEY = 'start'
export const END_KEY = 'end'

// ---------------------------------------------------------------- 类型

export interface WfAssignee {
  type: WfAssigneeType
  /** user → userId；role → roleId；org 类可为 null（后端 `Long`，**必须发数字**） */
  value: number | null
}

export interface WfCounterSign {
  mode: WfCounterSignMode
  /** 仅 mode=ratio 参与判定，区间 (0,1]；其它模式保留值但后端忽略 */
  ratio: number | null
}

export interface WfConditionBranch {
  expr: string
  target: string
}

export interface WfCondition {
  branches: WfConditionBranch[]
  /** JSON 键就是 `default`（Java 侧映射 `defaultTarget`） */
  default: string
}

/** v2 节点 */
export interface WfNode {
  /** 稳定 key；start/end 恒为 `start`/`end` */
  key: string
  /** 白名单 6 类；外部脏数据可能为未知字符串（原样保留，交 R9/载入层拦截） */
  type: WfNodeTypeAny
  name: string
  assignee: WfAssignee | null
  /** 线性后继；condition 节点恒为 null（走 branches） */
  next: string | null
  /** 仅 countersign */
  countersign?: WfCounterSign | null
  /** 仅 condition */
  condition?: WfCondition | null
  /** 画布坐标（引擎无关字段；后端 `@JsonIgnoreProperties(ignoreUnknown=true)` 忽略） */
  x?: number
  y?: number
}

/** v2 连线（派生，内层键是 `from/to` 不是 source/target） */
export interface WfEdge {
  from: string
  to: string
}

/** v2 图结构 */
export interface WfGraphV2 {
  version: 2
  vars: unknown[]
  nodes: WfNode[]
  edges: WfEdge[]
}

/** v1 节点（与后端 `FlowNode` 字段一一对应，勿改名） */
export interface WfNodeV1 {
  nodeName: string
  assigneeType: string
  assigneeValue: number | null
}

/** v1 兼容状态（**前端本地状态**，后端不返回该字段） */
export type WfV1Compat = 'full' | 'degraded'

export interface WfV1Projection {
  nodeJson: WfNodeV1[]
  v1Compat: WfV1Compat
  /** 降级时被丢弃的节点类型/名称，供 UI 提示与自测断言 */
  v1Skipped: string[]
}

// ---------------------------------------------------------------- 构造

let seq = 0

/** 生成稳定、无明显碰撞的节点 key（锚点勿用此函数） */
export function genNodeKey(type: WfNodeTypeAny = 'approve'): string {
  seq += 1
  return `${type}_${Date.now().toString(36)}${seq.toString(36)}`
}

export function startNode(): WfNode {
  return { key: START_KEY, type: 'start', name: '开始', assignee: null, next: null }
}

export function endNode(): WfNode {
  return { key: END_KEY, type: 'end', name: '结束', assignee: null, next: null }
}

export function newApproveNode(name = '审批节点'): WfNode {
  return { key: genNodeKey('approve'), type: 'approve', name, assignee: null, next: null }
}

export function newCountersignNode(name = '会签节点'): WfNode {
  return {
    key: genNodeKey('countersign'),
    type: 'countersign',
    name,
    assignee: null,
    next: null,
    countersign: { mode: 'all', ratio: null }
  }
}

export function newConditionNode(name = '条件分支'): WfNode {
  return {
    key: genNodeKey('condition'),
    type: 'condition',
    name,
    assignee: null,
    next: null,
    condition: { branches: [], default: '' }
  }
}

export function newCcNode(name = '抄送节点'): WfNode {
  return { key: genNodeKey('cc'), type: 'cc', name, assignee: null, next: null }
}

/** 按类型新建节点（画布左栏拖入用） */
export function newTypedNode(type: WfNodeType): WfNode {
  switch (type) {
    case 'start':
      return startNode()
    case 'end':
      return endNode()
    case 'countersign':
      return newCountersignNode()
    case 'condition':
      return newConditionNode()
    case 'cc':
      return newCcNode()
    default:
      return newApproveNode()
  }
}

/** 默认模板：开始 → 部门负责人审批 → 结束（**已连线**，`next` 直接写好） */
export function defaultApproveNodes(): WfNode[] {
  return [newApproveNode('部门负责人审批')]
}

/** 新建定义时的默认整图（已串成链并布局） */
export function defaultGraphNodes(): WfNode[] {
  const approve = newApproveNode('部门负责人审批')
  const s: WfNode = { ...startNode(), next: approve.key }
  const a: WfNode = { ...approve, next: END_KEY }
  return autoLayout([s, a, endNode()])
}

// ---------------------------------------------------------------- 图算法

/** 节点后继（condition 走 branches + default，其余走 next） */
export function successors(node: WfNode | undefined | null): string[] {
  if (!node) return []
  if (node.type === 'condition') {
    const out: string[] = []
    for (const b of node.condition?.branches ?? []) {
      if (b && b.target) out.push(b.target)
    }
    if (node.condition?.default) out.push(node.condition.default)
    return out
  }
  return node.next ? [node.next] : []
}

/**
 * 由 `next`/`branches` 派生 `edges`（保序）。
 *
 * **condition 特例**：`branches[].target` 逐条产边，`default` 单独一条边，**不做跨类去重**。
 * 于是 `expr→X` + `default→X` 会同时保留两条边（N-01 验收句 2）——v2 里它们是
 * 语义不同的两条出边（命中 / 兜底），合并成一条会丢掉 default 语义。
 * 其余节点仍按键去重（防御脏数据）。
 */
export function deriveEdges(nodes: WfNode[]): WfEdge[] {
  const out: WfEdge[] = []
  const seen = new Set<string>()
  for (const n of nodes) {
    if (n.type === 'condition') {
      for (const b of n.condition?.branches ?? []) {
        if (b?.target) out.push({ from: n.key, to: b.target })
      }
      if (n.condition?.default) out.push({ from: n.key, to: n.condition.default })
      continue
    }
    for (const to of successors(n)) {
      const id = `${n.key}->${to}`
      if (seen.has(id)) continue
      seen.add(id)
      out.push({ from: n.key, to })
    }
  }
  return out
}

/** 当前图是否含非线性要素（决定 v1 是否降级） */
export function hasNonLinear(nodes: WfNode[]): boolean {
  return nodes.some((n) => n.type === 'countersign' || n.type === 'condition' || n.type === 'cc')
}

/** 规范化单个节点的输出字段顺序（保证二次保存字节级稳定，A05） */
function serializeNode(n: WfNode): Record<string, unknown> {
  const o: Record<string, unknown> = {
    key: n.key,
    type: n.type,
    name: n.name ?? ''
  }
  o.assignee = n.assignee ? { type: n.assignee.type, value: n.assignee.value } : null
  o.next = n.type === 'condition' ? null : (n.next ?? null)
  if (n.type === 'countersign') {
    o.countersign = {
      mode: n.countersign?.mode ?? 'all',
      // 非 ratio 模式不带 ratio，避免无意义漂移
      ratio: n.countersign?.mode === 'ratio' ? (n.countersign?.ratio ?? null) : null
    }
  }
  if (n.type === 'condition') {
    o.condition = {
      branches: (n.condition?.branches ?? []).map((b) => ({ expr: b.expr ?? '', target: b.target ?? '' })),
      default: n.condition?.default ?? ''
    }
  }
  if (typeof n.x === 'number') o.x = Math.round(n.x)
  if (typeof n.y === 'number') o.y = Math.round(n.y)
  return o
}

/** 节点数组 → v2 图（`edges` 由 `next`/`branches` 派生） */
export function toGraphV2(nodes: WfNode[]): WfGraphV2 {
  return {
    version: 2,
    vars: [],
    nodes: nodes.map(serializeNode) as unknown as WfNode[],
    edges: deriveEdges(nodes)
  }
}

/**
 * v1 投影（DoD8 双写边界）。
 *
 * - `full`：全部节点都是 start/approve/end 的线性链 → v1 = 全部 approve（保序）
 * - `degraded`：含 countersign/condition/cc → `countersign → approve`（保 name/assignee），
 *   `condition`/`cc` 丢弃并记入 `v1Skipped`
 *
 * ⚠️ 返回的 `nodeJson` 可能为 `[]`（零审批节点图）——调用方**必须先拦**
 * 「至少 1 个审批节点」，否则后端 400「节点配置至少包含一个节点」。
 */
export function buildV1Projection(nodes: WfNode[]): WfV1Projection {
  const sorted = orderByChain(nodes)
  const v1: WfNodeV1[] = []
  const skipped: string[] = []
  let degraded = false

  for (const n of sorted) {
    if (n.type === 'start' || n.type === 'end') continue
    if (n.type === 'approve' || n.type === 'countersign') {
      if (n.type === 'countersign') degraded = true
      v1.push({
        nodeName: n.name || (n.type === 'countersign' ? '会签节点' : '审批节点'),
        assigneeType: n.assignee ? n.assignee.type : 'dept_leader',
        assigneeValue: n.assignee ? n.assignee.value : null
      })
      continue
    }
    degraded = true
    skipped.push(`${n.type}:${n.name || n.key}`)
  }
  return { nodeJson: v1, v1Compat: degraded ? 'degraded' : 'full', v1Skipped: skipped }
}

/** 仅取 v1 数组（mock/列表兼容入口；等于 `buildV1Projection().nodeJson`） */
export function toNodeJsonV1(nodes: WfNode[]): WfNodeV1[] {
  return buildV1Projection(nodes).nodeJson
}

/**
 * 按 start→next 链把节点排成线性顺序（v1 投影保序用）。
 * 链断裂/孤立/分支节点按原数组顺序补在后面，保证不丢节点。
 */
export function orderByChain(nodes: WfNode[]): WfNode[] {
  const byKey = new Map(nodes.map((n) => [n.key, n]))
  const ordered: WfNode[] = []
  const seen = new Set<string>()
  let cur: string | null = byKey.has(START_KEY) ? START_KEY : (nodes[0]?.key ?? null)
  while (cur && byKey.has(cur) && !seen.has(cur)) {
    const node = byKey.get(cur) as WfNode
    seen.add(cur)
    ordered.push(node)
    const nx = successors(node)
    cur = nx.length === 1 ? nx[0] : null
  }
  for (const n of nodes) if (!seen.has(n.key)) ordered.push(n)
  return ordered
}

/** 兼容别名（P1 调用点仍用 orderLinear） */
export function orderLinear(nodes: WfNode[], _edges: WfEdge[] = []): WfNode[] {
  return orderByChain(nodes)
}

// ---------------------------------------------------------------- 布局

/** 简单分层自动布局：按 BFS 深度排 y，同层顺序排 x */
export function autoLayout(nodes: WfNode[], opts?: { x0?: number; y0?: number; dx?: number; dy?: number }): WfNode[] {
  const x0 = opts?.x0 ?? 80
  const y0 = opts?.y0 ?? 60
  const dy = opts?.dy ?? 90
  const dx = opts?.dx ?? 220
  const byKey = new Map(nodes.map((n) => [n.key, n]))
  const depth = new Map<string, number>()
  const startKey = byKey.has(START_KEY) ? START_KEY : nodes[0]?.key
  if (startKey) {
    const queue: Array<[string, number]> = [[startKey, 0]]
    depth.set(startKey, 0)
    while (queue.length) {
      const [k, d] = queue.shift() as [string, number]
      for (const nx of successors(byKey.get(k))) {
        if (byKey.has(nx) && !depth.has(nx)) {
          depth.set(nx, d + 1)
          queue.push([nx, d + 1])
        }
      }
    }
  }
  const rows = new Map<number, number>()
  let maxDepth = 0
  for (const d of depth.values()) maxDepth = Math.max(maxDepth, d)
  return nodes.map((n) => {
    const d = depth.get(n.key) ?? maxDepth + 1
    const row = rows.get(d) ?? 0
    rows.set(d, row + 1)
    if (typeof n.x === 'number' && typeof n.y === 'number') return n
    return { ...n, x: x0 + d * dx, y: y0 + row * dy }
  })
}

// ---------------------------------------------------------------- 反序列化

/** 解析字符串 JSON，失败返回 undefined（不抛，避免脏数据把页面带崩） */
function safeParse(text?: string | null): unknown {
  if (!text) return undefined
  try {
    return JSON.parse(text)
  } catch {
    return undefined
  }
}

function normalizeNodeAssignee(obj: Record<string, unknown>): WfAssignee | null {
  if (obj.assignee && typeof obj.assignee === 'object') return normalizeAssignee(obj.assignee)
  // v1 扁平写法（`assigneeType`/`assigneeValue` 直接挂在节点上）
  if (typeof obj.assigneeType === 'string' && obj.assigneeType.trim()) {
    return normalizeAssignee({ type: obj.assigneeType, value: obj.assigneeValue })
  }
  return null
}

function normalizeAssignee(raw: unknown): WfAssignee | null {
  if (!raw || typeof raw !== 'object') return null
  const obj = raw as Record<string, unknown>
  // 优先 `type`（v2），回落 `assigneeType`（v1）；空串视为未配置
  let type = ''
  for (const cand of [obj.type, obj.assigneeType]) {
    if (typeof cand === 'string' && cand.trim()) {
      type = cand.trim()
      break
    }
  }
  // ⚠️ 不在白名单的类型**原样保留**：读取不丢数据，由 R12 报「类型非法」交给用户改，
  //    不做静默降级/改写成 dept_leader（tech 审 2026-10-18 ③）
  if (!type) return null
  const rawValue = obj.value ?? obj.assigneeValue
  let value: number | null = null
  if (typeof rawValue === 'number' && Number.isFinite(rawValue)) value = rawValue
  else if (typeof rawValue === 'string' && rawValue.trim() !== '' && Number.isFinite(Number(rawValue))) {
    // 老数据可能存字符串；后端 `Long` 只收数字 ⇒ 归一化为 number
    value = Number(rawValue)
  }
  return { type: type as WfAssigneeType, value }
}

/**
 * 读取时的类型归一：**只做 trim，不做白名单改写**。
 *
 * 历史实现把未知类型兜成 `approve`（静默降级），会让 `timer`/`delay` 之类
 * 脏数据伪装成审批节点并掩盖 R9 —— CEO 硬规则① 明令禁止。现在原样保留，
 * 由 `validateGraph` 报 R9 + 设计器载入层拒绝加载。
 */
function normalizeNodeType(raw: unknown): WfNodeTypeAny {
  return String(raw ?? '').trim()
}

function normalizeCounterSign(raw: unknown): WfCounterSign | null {
  if (!raw || typeof raw !== 'object') return null
  const obj = raw as Record<string, unknown>
  const mode = String(obj.mode ?? '')
  const m = (WF_COUNTERSIGN_MODES as readonly string[]).includes(mode)
    ? (mode as WfCounterSignMode)
    : 'all'
  const rawRatio = obj.ratio
  const ratio =
    typeof rawRatio === 'number' && Number.isFinite(rawRatio)
      ? rawRatio
      : typeof rawRatio === 'string' && rawRatio.trim() !== '' && Number.isFinite(Number(rawRatio))
        ? Number(rawRatio)
        : null
  return { mode: m, ratio }
}

function normalizeCondition(raw: unknown): WfCondition | null {
  if (!raw || typeof raw !== 'object') return null
  const obj = raw as Record<string, unknown>
  const branchesRaw = Array.isArray(obj.branches) ? obj.branches : []
  const branches: WfConditionBranch[] = branchesRaw
    .filter((b): b is Record<string, unknown> => !!b && typeof b === 'object')
    .map((b) => ({ expr: String(b.expr ?? ''), target: String(b.target ?? '') }))
  const def = obj.default ?? obj.defaultTarget
  return { branches, default: typeof def === 'string' ? def : '' }
}

/** 原始 v2 节点 → 内部 WfNode（不丢字段、不做链修复） */
export function normalizeNode(raw: unknown): WfNode | null {
  if (!raw || typeof raw !== 'object') return null
  const obj = raw as Record<string, unknown>
  const type = normalizeNodeType(obj.type)
  // 未知类型缺 key 时用中性前缀 `node_`：不让 key 暗示成 approve（tech 复核意见①）
  const key = String(obj.key ?? '').trim() || genNodeKey(isKnownNodeType(type) ? type : 'node')
  const node: WfNode = {
    key,
    type,
    name: String(obj.name ?? obj.nodeName ?? '').trim(),
    assignee: normalizeNodeAssignee(obj),
    next: typeof obj.next === 'string' && obj.next ? obj.next : null
  }
  if (typeof obj.x === 'number') node.x = obj.x
  if (typeof obj.y === 'number') node.y = obj.y
  if (type === 'countersign') node.countersign = normalizeCounterSign(obj.countersign) ?? { mode: 'all', ratio: null }
  if (type === 'condition') node.condition = normalizeCondition(obj.condition) ?? { branches: [], default: '' }
  return node
}

/**
 * v1 `node_json` → 节点数组（补 start/end 锚点）。
 *
 * **键规则必须与后端 `WfGraphCodec.fromV1` 逐字一致**（契约 A2 / C-02）：
 * 审批节点 key = `n1..nk`（按 v1 顺序，**忽略** v1 里的任何 key 字段），
 * 名称为空时后端回落 `节点${i+1}`，因此前端同款回落 —— 否则同一 v1 定义
 * 前后端得到不同 key 集，二次保存 key 漂移、在途实例任务对不上节点。
 */
export function nodesFromNodeJsonV1(arr: unknown): WfNode[] {
  const list = Array.isArray(arr) ? arr : []
  const approves: WfNode[] = list.map((raw, i) => {
    const obj = (raw && typeof raw === 'object' ? raw : {}) as Record<string, unknown>
    const name = String(obj.nodeName ?? '').trim() || `节点${i + 1}`
    return {
      key: `n${i + 1}`,
      type: 'approve' as WfNodeType,
      name,
      assignee: normalizeNodeAssignee(obj),
      next: null
    }
  })
  for (let i = 0; i < approves.length; i++) {
    approves[i].next = i + 1 < approves.length ? approves[i + 1].key : END_KEY
  }
  const start = startNode()
  start.next = approves.length ? approves[0].key : END_KEY
  return autoLayout([start, ...approves, endNode()])
}

/**
 * 定义内容 → v2 图。
 * 优先解析 v2 `graph_json`；缺失/损坏回退 v1 `node_json`；再退默认模板。
 * **不修图**（不补锚点、不重排）：保留后端/老数据原样，交给 `validateGraph` 报错。
 */
export interface WfUnknownTypeNode {
  key: string
  type: string
}

/** v2 图 + 载入诊断（`unknownTypes` 非空 ⇒ **拒绝加载**，不渲染、不静默降级） */
export interface WfGraphLoadResult extends WfGraphV2 {
  unknownTypes: WfUnknownTypeNode[]
}

/** 载入错误文案（设计器横幅与自测共用同一口径） */
export function unknownTypeMessage(list: WfUnknownTypeNode[]): string {
  const detail = list.map((n) => `节点[${n.key}] 类型 "${n.type}"`).join('；')
  return `存在未知节点类型，已拒绝加载：${detail}。白名单为 ${WF_NODE_TYPES.join('/')}；请联系后端确认或用支持的类型重建该节点。`
}

export function graphFromDefContent(def: { nodeJson?: string | null; graphJson?: string | null }): WfGraphLoadResult {
  const empty: WfGraphV2 = { version: 2, vars: [], nodes: [], edges: [] }
  const graph = safeParse(def.graphJson) as Record<string, unknown> | undefined
  if (graph && typeof graph === 'object' && Array.isArray(graph.nodes) && graph.nodes.length) {
    const nodes = (graph.nodes as unknown[]).map(normalizeNode).filter((n): n is WfNode => !!n)
    const unknownTypes = nodes
      .filter((n) => !isKnownNodeType(n.type))
      .map((n) => ({ key: n.key, type: String(n.type) }))
    // 硬规则①：未知 type **拒绝加载 + 显式报错**，不做任何降级/兜底
    if (unknownTypes.length) return { ...empty, unknownTypes }
    if (nodes.length) {
      return { version: 2, vars: [], nodes: autoLayout(nodes), edges: deriveEdges(nodes), unknownTypes: [] }
    }
  }
  const v1 = safeParse(def.nodeJson)
  // nodeJson 只要是 JSON 数组（含 `[]`）就走 v1 转换，与后端 `WfGraphCodec.fromV1` 对齐
  if (Array.isArray(v1)) {
    const nodes = nodesFromNodeJsonV1(v1)
    return { version: 2, vars: [], nodes, edges: deriveEdges(nodes), unknownTypes: [] }
  }
  const nodes = defaultGraphNodes()
  return { version: 2, vars: [], nodes, edges: deriveEdges(nodes), unknownTypes: [] }
}

/** 兼容入口（P1/mock 用）：定义内容 → 有序节点数组 */
export function nodesFromDefContent(def: { nodeJson?: string | null; graphJson?: string | null }): WfNode[] {
  return graphFromDefContent(def).nodes
}

// ---------------------------------------------------------------- 展示

/** 判断节点是否为可编辑的审批节点 */
export function isApprove(n: WfNode): boolean {
  return n.type === 'approve'
}

/** 处理人展示文案（4 类口径） */
export function assigneeText(
  n: WfNode,
  dict?: { users?: Record<number, string>; roles?: Record<number, string> }
): string {
  if (!n.assignee) return '未配置'
  const { type, value } = n.assignee
  if (value == null) return assigneeTypeLabel(type)
  if (type === 'user') return dict?.users?.[value] || `用户#${value}`
  if (type === 'role') return dict?.roles?.[value] || `角色#${value}`
  return `${assigneeTypeLabel(type)}#${value}`
}

/** 节点副标题（画布第二行） */
export function nodeSubtitle(n: WfNode): string {
  switch (n.type) {
    case 'start':
      return '流程入口'
    case 'end':
      return '流程出口'
    case 'countersign': {
      const mode = n.countersign?.mode ?? 'all'
      const label = COUNTERSIGN_MODE_LABEL[mode]
      const ratio = mode === 'ratio' ? ` ≥${n.countersign?.ratio ?? '?'}` : ''
      return `${assigneeText(n)} · ${label}${ratio}`
    }
    case 'condition':
      return `${n.condition?.branches?.length ?? 0} 分支 + 默认`
    default:
      return assigneeText(n)
  }
}
