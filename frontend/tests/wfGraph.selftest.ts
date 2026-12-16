/**
 * `wfGraph` / `wfValidate` 逻辑自测（无测试框架，直接 node 跑）。
 *
 * 运行：
 *   npx esbuild tests/wfGraph.selftest.ts --bundle --platform=node --outfile=/tmp/wf-selftest.cjs \
 *     && node /tmp/wf-selftest.cjs
 *
 * 覆盖点与 TC-M2 对应：
 *   B01/B02/B03/B04 防环（含自环）｜C01–C07 连线合法性｜E01–E09 属性边界
 *   F01/F02 v1 双写边界｜R8–R19 与后端同序同文案
 *
 * **口径来源是后端代码**（`WfDefValidator.java`），不是契约草案。
 */
import {
  END_KEY,
  START_KEY,
  buildV1Projection,
  deriveEdges,
  newApproveNode,
  newCcNode,
  newConditionNode,
  newCountersignNode,
  startNode,
  endNode,
  toGraphV2,
  normalizeNode,
  graphFromDefContent,
  nodesFromNodeJsonV1,
  isKnownNodeType,
  nodeMeta,
  unknownTypeMessage,
  WF_ASSIGNEE_TYPES,
  WF_ASSIGNEE_TYPES_UI,
  WF_ASSIGNEE_TYPES_PENDING,
  type WfNode
} from '../src/utils/wfGraph'
import { checkConnect, findCycle, validateConditionExpr, validateGraph } from '../src/utils/wfValidate'

let pass = 0
const fails: string[] = []

function ok(name: string, cond: boolean, extra?: unknown) {
  if (cond) {
    pass++
  } else {
    fails.push(`${name}${extra === undefined ? '' : ` → ${JSON.stringify(extra)}`}`)
  }
}

function rules(nodes: WfNode[]): string[] {
  return validateGraph(nodes).map((i) => i.rule)
}
function msgs(nodes: WfNode[]): string[] {
  return validateGraph(nodes).map((i) => i.message)
}
function hasRule(nodes: WfNode[], rule: string): boolean {
  return rules(nodes).includes(rule)
}

/** 线性 start → approve → end */
function linearOk(): WfNode[] {
  const a = { ...newApproveNode('审批A'), key: 'a1', assignee: { type: 'user' as const, value: 7 }, next: END_KEY }
  return [{ ...startNode(), next: 'a1' }, a, endNode()]
}

// ---------------------------------------------------------------- 基线：合法图

ok('基线线性图应无 error', rules(linearOk()).length === 0, msgs(linearOk()))

// ---------------------------------------------------------------- R10 唯一 start/end

ok('R10 缺 start 报错', hasRule([{ ...newApproveNode('x'), key: 'x' }], 'R10'))
ok(
  'R10 两个 start 报错',
  msgs([{ ...startNode(), key: 's2', next: END_KEY }, startNode(), endNode()]).some((m) =>
    m.includes('必须且只能有一个 start 节点，实际 2 个')
  )
)

// ---------------------------------------------------------------- R11 start 配处理人

ok(
  'R11 start 配 assignee 报错',
  msgs([{ ...startNode(), assignee: { type: 'user', value: 1 }, next: END_KEY }, endNode()]).some((m) =>
    m.includes('不应配置处理人')
  )
)

// ---------------------------------------------------------------- R12 处理人
// 后端实况：cc 无 assignee **不报错**（`if (!"cc".equals(nodeType))`）

{
  const nodes: WfNode[] = [{ ...startNode(), next: 'cc1' }, { ...newCcNode('抄送'), key: 'cc1', next: END_KEY }, endNode()]
  ok('R12 cc 无 assignee 不报错（后端实况）', !hasRule(nodes, 'R12'), msgs(nodes))
}
{
  const nodes: WfNode[] = [{ ...startNode(), next: 'a1' }, { ...newApproveNode('审'), key: 'a1', next: END_KEY }, endNode()]
  ok('R12 approve 无 assignee 报错', hasRule(nodes, 'R12'))
}
{
  const nodes: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('审'), key: 'a1', assignee: { type: 'user', value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 user 类型缺 value 报错', msgs(nodes).some((m) => m.includes('必须指定 value')))
}
{
  const nodes: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('审'), key: 'a1', assignee: { type: 'dept_leader', value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 dept_leader 允许 value=null', !hasRule(nodes, 'R12'), msgs(nodes))
}
{
  // tech 审 ③：白名单对齐后端 `GraphNode.ASSIGNEE_TYPES` 6 类 ⇒ superior/form 合法
  const nodes: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('审'), key: 'a1', assignee: { type: 'superior', value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 superior 合法（6 类白名单）', !hasRule(nodes, 'R12'), msgs(nodes))
}
{
  const nodes: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('审'), key: 'a1', assignee: { type: 'form', value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 form 合法（6 类白名单）', !hasRule(nodes, 'R12'), msgs(nodes))
}
{
  // 未知类型仍判非法（不静默放行）
  const nodes: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('审'), key: 'a1', assignee: { type: 'group' as never, value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 未知类型 group 被拒', hasRule(nodes, 'R12'))
}
{
  // cc 填了 assignee 时类型必须合法（tech 审 ①）
  const nodes: WfNode[] = [
    { ...startNode(), next: 'cc1' },
    { ...newCcNode('抄送'), key: 'cc1', assignee: { type: 'group' as never, value: null }, next: END_KEY },
    endNode()
  ]
  ok('R12 cc 配非法类型仍报错', hasRule(nodes, 'R12'))
}
{
  ok('白名单 6 类 / 下拉 4 类 / 待生效 2 类', WF_ASSIGNEE_TYPES.length === 6 && WF_ASSIGNEE_TYPES_UI.length === 4 && WF_ASSIGNEE_TYPES_PENDING.length === 2)
}

// ------------------------------------------------- v2 读取不丢 assignee（D-01 回归）
{
  const raw = {
    key: 'a1',
    type: 'approve',
    name: '部门负责人审批',
    assignee: { type: 'user', value: 1 },
    next: 'end'
  }
  const n = normalizeNode(raw)
  ok('D-01 v2 读取保留 assignee', !!n && n.assignee?.type === 'user' && n.assignee?.value === 1, n)
}
{
  const raw = { key: 'a1', type: 'approve', name: '旧图', assignee: { type: 'superior', value: null }, next: 'end' }
  const n = normalizeNode(raw)
  ok('D-01 superior 旧数据读取保留（不改写 dept_leader）', !!n && n.assignee?.type === 'superior', n)
}
{
  const raw = { key: 'a1', type: 'approve', name: '未知类型', assignee: { type: 'group', value: 7 }, next: 'end' }
  const n = normalizeNode(raw)
  ok('未知类型读取保留原值，交 R12 报错', !!n && (n.assignee?.type as string) === 'group' && n.assignee?.value === 7, n)
}

{
  // 回归：节点 assignee 显式为 null 时**不得**回落到节点自身（曾把 start 读成 assignee.type='start'）
  const n = normalizeNode({ key: 'start', type: 'start', name: '开始', assignee: null, next: 'a1' })
  ok('assignee:null 的 start 不被误读为有处理人', !!n && n.assignee === null, n)
}
{
  // v1 扁平写法仍要认
  const n = normalizeNode({ key: 'a1', type: 'approve', name: '旧', assigneeType: 'role', assigneeValue: 2, next: 'end' })
  ok('v1 扁平 assigneeType 读取正常', !!n && n.assignee?.type === 'role' && n.assignee?.value === 2, n)
}

// ---------------------------------------------------------------- R13 会签

{
  const mk = (mode: string, ratio: number | null): WfNode[] => [
    { ...startNode(), next: 'cs' },
    {
      ...newCountersignNode('会签'),
      key: 'cs',
      assignee: { type: 'role', value: 3 },
      countersign: { mode: mode as never, ratio },
      next: END_KEY
    },
    endNode()
  ]
  ok('E01/E02 mode=all 合法', !hasRule(mk('all', null), 'R13'), msgs(mk('all', null)))
  ok('E03 ratio=0.66 合法', !hasRule(mk('ratio', 0.66), 'R13'), msgs(mk('ratio', 0.66)))
  ok('E04 ratio=1 合法（区间 (0,1]）', !hasRule(mk('ratio', 1), 'R13'), msgs(mk('ratio', 1)))
  ok('E05 ratio=0 拒', hasRule(mk('ratio', 0), 'R13'))
  ok('E06 ratio=1.01 拒', hasRule(mk('ratio', 1.01), 'R13'))
  ok('E06 ratio=-0.1 拒', hasRule(mk('ratio', -0.1), 'R13'))
  ok('E06 ratio=null 拒', msgs(mk('ratio', null)).some((m) => m.includes('必须指定 ratio')))
  ok('R13 mode 非法拒', hasRule(mk('majority', null), 'R13'))
}

// ---------------------------------------------------------------- R14 条件

function condGraph(defaultTarget: string, branches: Array<{ expr: string; target: string }>): WfNode[] {
  return [
    { ...startNode(), next: 'c1' },
    { ...newConditionNode('条件'), key: 'c1', condition: { branches, default: defaultTarget } },
    { ...newApproveNode('甲'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    { ...newApproveNode('乙'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
}

ok(
  'C04 分支缺 expr 拒',
  messagesHas(condGraph('a2', [{ expr: '', target: 'a1' }]), '缺少表达式(expr)')
)
ok('C05 缺 default 拒', messagesHas(condGraph('', [{ expr: 'x > 1', target: 'a1' }]), '必须配置 default 分支'))
ok(
  'C05 default 悬空拒',
  messagesHas(condGraph('nope', [{ expr: 'x > 1', target: 'a1' }]), 'default 指向不存在的节点')
)
ok(
  'C04 分支 target 悬空拒',
  messagesHas(condGraph('a2', [{ expr: 'x > 1', target: 'nope' }]), 'target 指向不存在的节点')
)
ok(
  'R14 无分支拒',
  messagesHas(condGraph('a1', []), '至少需要一个分支'),
  msgs(condGraph('a1', []))
)
{
  const g = condGraph('a2', [{ expr: 'x > 1', target: 'a1' }])
  g[1].next = 'a1'
  ok('R14 condition 同时配 next 拒', messagesHas(g, '不应同时配置 next'))
}
{
  // E08 多分支顺序不重排 + 分支全连通时无 error
  const g = condGraph('a3', [
    { expr: 'amount > 10000', target: 'a1' },
    { expr: 'level == 2', target: 'a2' }
  ])
  g.splice(4, 0, { ...newApproveNode('丙'), key: 'a3', assignee: { type: 'user', value: 3 }, next: END_KEY })
  ok('E08 三分支+default 合法且顺序保持', rules(g).length === 0, msgs(g))
  const v2 = toGraphV2(g)
  const cond = v2.nodes.find((n) => n.key === 'c1')
  ok(
    'E08 branches 顺序不重排',
    JSON.stringify(cond?.condition?.branches.map((b) => b.target)) === JSON.stringify(['a1', 'a2'])
  )
  ok(
    'F5 派生边含分支+默认（c1→a1/a2/a3）',
    JSON.stringify(deriveEdges(g).filter((e) => e.from === 'c1').map((e) => e.to).sort()) ===
      JSON.stringify(['a1', 'a2', 'a3'])
  )
}

// ---------------------------------------------------------------- R15 next

{
  const g = linearOk()
  g[1].next = 'ghost'
  ok('R15 next 悬空拒', messagesHas(g, 'next 指向不存在的节点：ghost'))
}
{
  const g: WfNode[] = [{ ...startNode(), next: END_KEY }, { ...endNode(), next: 'start' }]
  ok('R15 end.next 非空拒', messagesHas(g, '不应有 next'))
}

// ---------------------------------------------------------------- R17 连通性

{
  const g = linearOk()
  g.push({ ...newApproveNode('孤立'), key: 'zz', assignee: { type: 'user', value: 9 } })
  ok('C06 孤立节点 → 从 start 不可达', messagesHas(g, '从 start 不可达'))
  ok('C06 孤立节点 → 无法到达 end', messagesHas(g, '无法到达 end'))
}
{
  // 孤立 cc 同样拒（后端对 cc 一视同仁）
  const g = linearOk()
  g.push({ ...newCcNode('孤立抄送'), key: 'ccz' })
  ok('C06 孤立 cc 拒', messagesHas(g, '从 start 不可达'))
}

// ---------------------------------------------------------------- R18 防环

{
  const g: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('A'), key: 'a1', assignee: { type: 'user', value: 1 }, next: 'b1' },
    { ...newApproveNode('B'), key: 'b1', assignee: { type: 'user', value: 2 }, next: 'c1' },
    { ...newApproveNode('C'), key: 'c1', assignee: { type: 'user', value: 3 }, next: 'a1' },
    endNode()
  ]
  ok('B03 成环检测命中', findCycle(g) !== null)
  ok('B03 报「存在环」', messagesHas(g, '存在环'))
}
{
  const g: WfNode[] = [
    { ...startNode(), next: 'a1' },
    { ...newApproveNode('A'), key: 'a1', assignee: { type: 'user', value: 1 }, next: 'a1' },
    endNode()
  ]
  ok('B02 自环检测命中', findCycle(g) === 'a1')
}

// ---------------------------------------------------------------- F 组结构规则

{
  const g = linearOk()
  // start 加一条入边：把 end 的 next 指向 start（同时也会成环，这里只验 F1 存在）
  ok('F1 start 入边可检出', hasRule([{ ...startNode(), next: 'a1' }, g[1], { ...endNode(), next: START_KEY }], 'F1'))
}
{
  const g: WfNode[] = [
    { ...startNode(), next: 'a1' },
    {
      ...newApproveNode('双出'),
      key: 'a1',
      assignee: { type: 'user', value: 1 },
      next: 'a2',
      condition: null
    },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
  // 双出边只能由 condition 产生；这里人为构造：a2 的 next 也指向 a1 的另一目标 → 用 F4 需两条出边
  ok('F4 单出边合法时无 F4', !hasRule(g, 'F4'), msgs(g))
}
{
  const g: WfNode[] = [{ ...startNode(), next: END_KEY }, endNode()]
  ok('F6 零审批节点拒', hasRule(g, 'F6'))
  ok('F6 零审批节点 → v1 投影为空', buildV1Projection(g).nodeJson.length === 0)
}

// ---------------------------------------------------------------- R19 表达式

const exprCases: Array<[string, boolean, string?]> = [
  ['amount > 10000', true],
  ['status == "审批中"', true],
  ["level IN [1, 2, 3]", true],
  ["level NOT_IN [1]", true],
  ['amount BETWEEN 1 AND 100', true],
  ['a > 1 AND b < 2', true],
  ['(a > 1 OR b < 2) AND c == 3', true],
  ['', false],
  ['amount >> 1', false],
  ['foo.bar > 1', false],
  ['amount > 1; DROP TABLE', false],
  ['eval(1) > 0', false],
  ['amount >', false],
  ['amount > 1 AND', false]
]
for (const [expr, shouldPass] of exprCases) {
  const err = validateConditionExpr(expr)
  ok(`R19 ${JSON.stringify(expr)} ${shouldPass ? '应通过' : '应拒绝'}`, shouldPass ? err === null : err !== null, err)
}
ok('R19 白名单：越界字段拒', validateConditionExpr('zzz > 1', ['amount']) !== null)
ok('R19 白名单：命中字段通过', validateConditionExpr('amount > 1', ['amount']) === null)

// ---------------------------------------------------------------- v1 双写边界

{
  const lin = linearOk()
  const p = buildV1Projection(lin)
  ok('F01 纯线性 → v1Compat=full', p.v1Compat === 'full')
  ok('F01 纯线性 → v1 含 1 个审批', p.nodeJson.length === 1)
  ok('F01 v1 字段名对齐后端', JSON.stringify(Object.keys(p.nodeJson[0])) === JSON.stringify(['nodeName', 'assigneeType', 'assigneeValue']))
}
{
  const g: WfNode[] = [
    { ...startNode(), next: 'cs' },
    {
      ...newCountersignNode('会签'),
      key: 'cs',
      assignee: { type: 'role', value: 5 },
      countersign: { mode: 'all', ratio: null },
      next: 'cc1'
    },
    { ...newCcNode('抄送'), key: 'cc1', assignee: null, next: END_KEY },
    endNode()
  ]
  const p = buildV1Projection(g)
  ok('F02 含会签/抄送 → degraded', p.v1Compat === 'degraded')
  ok('F02 会签投影为 1 个 v1 审批节点', p.nodeJson.length === 1 && p.nodeJson[0].assigneeType === 'role')
  ok('F02 抄送被记入 v1Skipped', p.v1Skipped.some((s) => s.startsWith('cc:')))
  ok('F02 图本身合法', rules(g).length === 0, msgs(g))
}

// ---------------------------------------------------------------- 序列化稳定性（A05）

{
  const g = linearOk()
  const a = JSON.stringify(toGraphV2(g))
  const b = JSON.stringify(toGraphV2(JSON.parse(JSON.stringify(g)) as WfNode[]))
  ok('A05 二次序列化字节级等价', a === b)
  ok('A02 graph.version=2', JSON.parse(a).version === 2)
  ok('A02 edges 为 {from,to}', JSON.stringify(Object.keys(JSON.parse(a).edges[0])) === JSON.stringify(['from', 'to']))
}

function messagesHas(nodes: WfNode[], text: string): boolean {
  return msgs(nodes).some((m) => m.includes(text))
}

// ---------------------------------------------------------------- 多路汇合（后端不查入度）

{
  // start→cond{b1→a1, default→a2}；a1→end；a2→end（两条入 end）
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    {
      ...newConditionNode('分流'),
      key: 'c1',
      condition: { branches: [{ expr: 'amount > 1', target: 'a1' }], default: 'a2' }
    },
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
  ok('多路汇合到 end 合法（无 F4/R17 错误）', msgs(g).length === 0, msgs(g))
}
{
  // 两个节点都指向同一审批节点 a2：多入合法
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    {
      ...newConditionNode('合流'),
      key: 'c1',
      condition: { branches: [{ expr: 'amount > 1', target: 'a1' }], default: 'a2' }
    },
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: 'a2' },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
  ok('双入同一节点合法（无 F4）', !hasRule(g, 'F4'), msgs(g))
  ok('双入同一节点校验全绿', msgs(g).length === 0, msgs(g))
  // 连线时也应放行第二条入边
  ok('checkConnect 允许多入', checkConnect(g, 'a1', 'a2') === null || !String(checkConnect(g, 'a1', 'a2')).includes('入边'), checkConnect(g, 'a1', 'a2'))
}
{
  // 条件节点不得有 next（R14 同后端）
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    { ...newConditionNode('C'), key: 'c1', next: END_KEY, condition: { branches: [], default: '' } },
    endNode()
  ]
  ok('condition 配 next 被拒（R14）', hasRule(g, 'R14'), msgs(g))
}
{
  // 单出约束：非 condition 节点两条出边 → F4
  const g: WfNode[] = [
    { ...startNode(), next: 'a1' },
    {
      ...newApproveNode('A1'),
      key: 'a1',
      assignee: { type: 'user', value: 1 },
      next: 'a2'
    },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    { ...newConditionNode('C'), key: 'c9' },
    endNode()
  ]
  // 人为造成 c9 也是 a1 的目标 → 用 successors 派生检查 F4 需要真双出，模型层 next 单值无法造；
  // 因此这里改为验 checkConnect 对已有出边的节点拒接
  ok('checkConnect 拒二次出边', String(checkConnect(g, 'a1', 'c9')).includes('只能有 1 条出边'), checkConnect(g, 'a1', 'c9'))
}

// ---------------------------------------------------------------- 硬规则①：未知 type 拒绝加载 / 禁降级 approve

{
  const n = normalizeNode({ key: 't1', type: 'timer', name: '定时器' })
  ok('未知 type 读取原样保留（不被改写成 approve）', n?.type === 'timer', n)
  ok('未知 type 不被判为合法节点类型', !isKnownNodeType(n?.type), n?.type)
  ok('未知 type 走灰色兜底样式（不伪装审批）', nodeMeta(String(n?.type)).label === '未知类型')
}
{
  const g = graphFromDefContent({
    graphJson: JSON.stringify({
      version: 2,
      nodes: [
        { key: 'start', type: 'start', name: '开始', next: 'tmr' },
        { key: 'tmr', type: 'timer', name: '定时器', next: 'end' },
        { key: 'end', type: 'end', name: '结束', next: null }
      ]
    })
  })
  ok('未知 type ⇒ 拒绝加载（nodes 为空，不进画布）', g.nodes.length === 0, g.nodes.map((x) => x.type))
  ok('未知 type ⇒ 显式报出节点 key/type', g.unknownTypes.length === 1 && g.unknownTypes[0].key === 'tmr' && g.unknownTypes[0].type === 'timer', g.unknownTypes)
  const msg = unknownTypeMessage(g.unknownTypes)
  ok('未知 type 报错文案含「已拒绝加载」与白名单', msg.includes('已拒绝加载') && msg.includes('condition'), msg)
}
{
  // R9 兜底：即便有人绕过载入层把未知类型塞进模型，校验也必须硬拦
  const g: WfNode[] = [
    { ...startNode(), next: 'x1' },
    { ...newApproveNode('脏'), key: 'x1', type: 'timer', assignee: { type: 'user', value: 1 }, next: END_KEY },
    endNode()
  ]
  ok('R9 未知 type 报「类型非法」', msgs(g).some((m) => m.includes('类型非法：timer')), msgs(g))
  ok('R9 未知 type 不触发 R12/R14 等连带误报（仅类型类错误）', !hasRule(g, 'R12'), msgs(g))
}

// ---------------------------------------------------------------- 硬规则②：condition 出边由 branches+default 派生

{
  const c = { ...newConditionNode('条件'), key: 'c1' }
  c.condition = { branches: [{ expr: 'amount > 1000', target: 'a1' }, { expr: 'amount > 500', target: 'a2' }], default: END_KEY }
  const nodes: WfNode[] = [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
  const serialized = (toGraphV2(nodes).nodes as unknown as Array<Record<string, unknown>>).find((x) => x.type === 'condition')
  ok('condition 序列化 next 恒为 null', serialized?.next === null, serialized?.next)
  const outs = deriveEdges(nodes).filter((e) => e.from === 'c1').map((e) => e.to).sort()
  ok(
    'condition 出边 = branches[].target + default（与数组相邻无关）',
    JSON.stringify(outs) === JSON.stringify(['a1', 'a2', END_KEY]),
    outs
  )
  ok('condition 整图校验无错误', rules(nodes).length === 0, msgs(nodes))
}
{
  // 手写 next 不得派生边；只能被 R14 拦下
  const c = { ...newConditionNode('条件'), key: 'c1', next: 'a9' }
  c.condition = { branches: [{ expr: 'amount > 1', target: 'a1' }], default: END_KEY }
  const nodes: WfNode[] = [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    endNode()
  ]
  ok('condition 手写 next 不参与派生边', !deriveEdges(nodes).some((e) => e.from === 'c1' && e.to === 'a9'), deriveEdges(nodes))
  ok('condition 手写 next 被 R14 拦下', msgs(nodes).some((m) => m.includes('不应同时配置 next')), msgs(nodes))
}

// ---------------------------------------------------------------- N-01：expr+default 同目标（放行 + 软提示 + 两条件边）

function n01Graph() {
  const c = { ...newConditionNode('条件'), key: 'c1' }
  // expr 与 default 指向同一节点 a1（N-01 核心形状）；图中保留审批节点以满足 F6
  c.condition = {
    branches: [{ expr: 'amount > 1000', target: 'a1' }],
    default: 'a1'
  }
  return [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    endNode()
  ] as WfNode[]
}
{
  const g = n01Graph()
  const errs = validateGraph(g).filter((i) => i.severity === 'error')
  ok('N-01 expr→X + default→X：errors[] 为空（放行）', errs.length === 0, errs.map((e) => e.message))
  const warns = validateGraph(g).filter((i) => i.severity === 'warn')
  ok('N-01 软提示恰好 1 条（按 condition 计一次）', warns.length === 1, warns.length)
  ok(
    'N-01 软提示文案含「命中走条件分支，未命中走默认」',
    warns[0]?.message.includes('命中走条件分支，未命中走默认'),
    warns[0]?.message
  )
  const edges = deriveEdges(g).filter((e) => e.from === 'c1')
  ok('N-01 两条边都在（expr + default 各一条）', edges.length === 2 && edges.every((e) => e.to === 'a1'), edges)
  // 落库 → 读回：branches 与 default 都在、目标都是 a1
  const first = graphFromDefContent({ graphJson: JSON.stringify(toGraphV2(g)) })
  const saved = JSON.stringify(toGraphV2(first.nodes))
  const back = graphFromDefContent({ graphJson: saved })
  const cBack = back.nodes.find((n) => n.key === 'c1')
  ok('N-01 读回：branches 与 default 同时保留', !!cBack?.condition?.branches.length && cBack?.condition?.default === 'a1', cBack?.condition)
  ok('N-01 读回：两条派生边都在', deriveEdges(back.nodes).filter((e) => e.from === 'c1').length === 2, deriveEdges(back.nodes))
  const saved2 = JSON.stringify(toGraphV2(back.nodes))
  ok('N-01 二次保存字节等价', saved === saved2, { saved, saved2 })
}
{
  const c = { ...newConditionNode('条件'), key: 'c1' }
  c.condition = { branches: [{ expr: 'amount > 1000', target: 'a1' }, { expr: 'amount > 500', target: 'a1' }], default: END_KEY }
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    endNode()
  ]
  const errs = validateGraph(g).filter((i) => i.severity === 'error')
  ok('N-01 exprA→X + exprB→X：硬拦 1 条', errs.length === 1, errs.map((e) => e.message))
  ok(
    'N-01 expr↔expr 文案「两个条件分支指向同一节点，请合并条件或改目标」',
    errs[0]?.message === '两个条件分支指向同一节点，请合并条件或改目标',
    errs[0]?.message
  )
  ok('N-01 expr↔expr 不落库（precheck 口径：errors 非空即不发请求）', errs.length > 0)
}
{
  // 防御性断言：两条 default 同目标（单值字段本不该出现）——模型层不产生、不进 errors
  const c = { ...newConditionNode('条件'), key: 'c1' }
  c.condition = { branches: [{ expr: 'amount > 1', target: 'a1' }], default: END_KEY }
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    endNode()
  ]
  const defEdges = deriveEdges(g).filter((e) => e.from === 'c1' && e.to === END_KEY)
  ok('N-01 防御：default 只有一条边（单值字段）', defEdges.length === 1, defEdges.length)
  ok('N-01 防御：无 default 重复误报', validateGraph(g).filter((i) => i.severity === 'error').length === 0)
}

// ---------------------------------------------------------------- C-02：v1 导入 key 与后端 n1..nk 一致

{
  const nodes = nodesFromNodeJsonV1([
    { nodeName: '部门负责人审批', assigneeType: 'user', assigneeValue: 2 },
    { nodeName: '', assigneeType: 'role', assigneeValue: 1 }
  ])
  ok('C-02 v1 key = n1..nk（与后端一致）', nodes.map((n) => n.key).join(',') === 'start,n1,n2,end', nodes.map((n) => n.key))
  ok('C-02 名称为空回落「节点N」（与后端一致）', nodes[2].name === '节点2', nodes[2].name)
  ok('C-02 线性链正确', nodes[0].next === 'n1' && nodes[1].next === 'n2' && nodes[2].next === END_KEY && nodes[3].next === null)
  ok('C-02 start/end 锚点恒为 start/end', nodes[0].key === START_KEY && nodes[3].key === END_KEY)
}
{
  const v1Json = JSON.stringify([{ nodeName: '审批A', assigneeType: 'user', assigneeValue: 7 }])
  const g = graphFromDefContent({ nodeJson: v1Json })
  const saved = JSON.stringify(toGraphV2(g.nodes))
  const reopened = graphFromDefContent({ graphJson: saved })
  const keys1 = g.nodes.map((n) => n.key).join(',')
  const keys2 = reopened.nodes.map((n) => n.key).join(',')
  ok('C-02 打开→保存→再打开 key 不变', keys1 === keys2 && keys1 === 'start,n1,end', { keys1, keys2 })
}
{
  const g = graphFromDefContent({ nodeJson: '[]' })
  ok('C-02 空 v1 数组 → start→end（对齐后端）', g.nodes.length === 2 && g.nodes[0].next === END_KEY, g.nodes.map((n) => n.key))
}

// ---------------------------------------------------------------- 连线即时校验与 F3 同口径

{
  const c = { ...newConditionNode('条件'), key: 'c1' }
  c.condition = { branches: [{ expr: 'amount > 1000', target: 'a1' }], default: '' }
  const g: WfNode[] = [
    { ...startNode(), next: 'c1' },
    c,
    { ...newApproveNode('A1'), key: 'a1', assignee: { type: 'user', value: 1 }, next: END_KEY },
    { ...newApproveNode('A2'), key: 'a2', assignee: { type: 'user', value: 2 }, next: END_KEY },
    endNode()
  ]
  ok('checkConnect expr→同分支目标：硬拦同类重复', String(checkConnect(g, 'c1', 'a1', 'branch')).includes('两个条件分支指向同一节点'), checkConnect(g, 'c1', 'a1', 'branch'))
  ok('checkConnect 允许分支与 default 指向同一节点', checkConnect(g, 'c1', 'a1', 'default') === null, checkConnect(g, 'c1', 'a1', 'default'))
}

// ---------------------------------------------------------------- 汇总

const total = pass + fails.length
if (fails.length) {
  for (const f of fails) console.log(`  ✗ ${f}`)
  throw new Error(`FAIL ${fails.length}/${total}`)
}
console.log(`PASS ${pass}/${total} · wfGraph/wfValidate 自测全绿`)
