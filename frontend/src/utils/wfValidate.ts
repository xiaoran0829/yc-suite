/**
 * 画布本地图校验（`validateGraph`）——**与后端 `WfDefValidator` R8–R19 同序同短路**。
 *
 * 为什么要同序：M2 的验收口径是"前端说 A、后端说 B"必须能对上。保存前本地拦截时，
 * 用户看到的错误顺序/文案应与后端 400 的 `errors[]` 逐条对得上，便于 QA 直接做
 * 「本地错误列表 vs 后端 errors 列表」的逐条比对。
 *
 * 后端顺序（`WfDefValidator#validateGraphV2`）：
 *   ① 节点 key/type（按数组序）→ ② start/end 计数 → ③ 逐节点语义（按 key 首次出现序）
 *   → ④ edges 引用完整性 → ⑤ 连通性（`starts==1 && ends==1` 才跑）
 *   → ⑥ 无环（`starts==1` 才跑）
 *
 * 本文件在其后追加 **F 组前端结构规则**（后端不校验、但画布必须拦）：
 *   F1 start 不得有入边 / F2 end 不得有出边 / F3 重复边 / F4 单出（多入合法）
 *   F5 condition 每条出边须有 expr 或 default / F6 至少 1 个审批节点（v1 双写硬约束）
 *
 * @see backend/.../service/WfDefValidator.java
 * @see backend/.../engine/ConditionEvaluatorImpl.java（表达式词法/语法，已在此逐条移植）
 */
import {
  END_KEY,
  START_KEY,
  WF_ASSIGNEE_TYPES,
  WF_COUNTERSIGN_MODES,
  WF_NODE_TYPES,
  successors,
  type WfAssigneeType,
  type WfCondition,
  type WfCounterSign,
  type WfNode
} from './wfGraph'

/** 单条校验结果 */
export interface WfIssue {
  /** 规则号：R8–R19 对齐后端；F1–F6 为前端结构规则 */
  rule: string
  message: string
  /** 定位到节点（画布高亮用） */
  nodeKey?: string
  /** 定位到连线（画布高亮用） */
  edge?: { from: string; to: string }
  severity: 'error' | 'warn'
}

/** 后端文案里的类型/枚举展示（与 Java `Set.toString` 的 `[a, b, c]` 风格一致） */
function javaSet(items: readonly string[]): string {
  return `[${items.join(', ')}]`
}

const NODE_TYPES_TEXT = javaSet(WF_NODE_TYPES)
const ASSIGNEE_TYPES_TEXT = javaSet(WF_ASSIGNEE_TYPES)
const MODES_TEXT = javaSet(WF_COUNTERSIGN_MODES)

// ============================ 表达式校验（ConditionEvaluatorImpl 移植） ============================

const OPERATORS = ['==', '!=', '>', '>=', '<', '<=', 'IN', 'NOT_IN', 'BETWEEN'] as const
const MAX_DEPTH = 16

class ExprError extends Error {}

type TokType =
  | 'FIELD'
  | 'OP'
  | 'VALUE'
  | 'AND'
  | 'OR'
  | 'LPAREN'
  | 'RPAREN'
  | 'LBRACKET'
  | 'RBRACKET'
  | 'COMMA'
  | 'EOF'

interface Tok {
  type: TokType
  text: string
  value?: unknown
}

function tok(type: TokType, text: string, value?: unknown): Tok {
  return { type, text, value }
}

function isDigit(c: string): boolean {
  return c >= '0' && c <= '9'
}
function isLetter(c: string): boolean {
  return /[A-Za-z]/.test(c)
}
function isLetterOrDigit(c: string): boolean {
  return isLetter(c) || isDigit(c)
}

/** 词法：非法字符（`.`/`$`/`;`/`=` 单用等）在词法层即拒，与后端一致 */
function tokenize(s: string): Tok[] {
  const out: Tok[] = []
  let i = 0
  const n = s.length
  while (i < n) {
    const c = s[i]
    if (/\s/.test(c)) {
      i++
      continue
    }
    switch (c) {
      case '(':
        out.push(tok('LPAREN', '('))
        i++
        continue
      case ')':
        out.push(tok('RPAREN', ')'))
        i++
        continue
      case '[':
        out.push(tok('LBRACKET', '['))
        i++
        continue
      case ']':
        out.push(tok('RBRACKET', ']'))
        i++
        continue
      case ',':
        out.push(tok('COMMA', ','))
        i++
        continue
      default:
        break
    }

    if (c === "'" || c === '"') {
      let sb = ''
      let j = i + 1
      while (j < n && s[j] !== c) {
        sb += s[j]
        j++
      }
      if (j >= n) throw new ExprError('字符串字面量未闭合')
      out.push(tok('VALUE', sb, sb))
      i = j + 1
      continue
    }

    if (c === '=' || c === '!' || c === '<' || c === '>') {
      if (i + 1 < n) {
        const two = c + s[i + 1]
        if (two === '==' || two === '!=' || two === '<=' || two === '>=') {
          out.push(tok('OP', two))
          i += 2
          continue
        }
      }
      if (c === '<' || c === '>') {
        out.push(tok('OP', c))
        i++
        continue
      }
      throw new ExprError(`非法算子：'${c}'`)
    }

    if (isDigit(c) || (c === '-' && i + 1 < n && isDigit(s[i + 1]))) {
      let j = i
      if (c === '-') j++
      while (j < n && (isDigit(s[j]) || s[j] === '.')) j++
      const raw = s.slice(i, j)
      const num = Number(raw)
      if (!Number.isFinite(num)) throw new ExprError(`非法数字字面量：'${raw}'`)
      out.push(tok('VALUE', raw, num))
      i = j
      continue
    }

    if (isLetter(c) || c === '_') {
      let j = i
      while (j < n && (isLetterOrDigit(s[j]) || s[j] === '_')) j++
      const word = s.slice(i, j)
      i = j
      switch (word) {
        case 'AND':
          out.push(tok('AND', word))
          break
        case 'OR':
          out.push(tok('OR', word))
          break
        case 'IN':
        case 'NOT_IN':
        case 'BETWEEN':
          out.push(tok('OP', word))
          break
        case 'true':
        case 'TRUE':
          out.push(tok('VALUE', word, true))
          break
        case 'false':
        case 'FALSE':
          out.push(tok('VALUE', word, false))
          break
        case 'null':
        case 'NULL':
          out.push(tok('VALUE', word, null))
          break
        default:
          out.push(tok('FIELD', word))
          break
      }
      continue
    }

    throw new ExprError(`非法字符：'${c}'（禁用脚本 / 函数调用 / 属性访问）`)
  }
  out.push(tok('EOF', ''))
  return out
}

class Cursor {
  private i = 0
  constructor(private readonly toks: Tok[]) {}
  peek(): Tok {
    return this.toks[this.i] ?? tok('EOF', '')
  }
  next(): Tok {
    const t = this.peek()
    // 末尾重复 EOF 时保持索引不越界
    if (this.i < this.toks.length - 1) this.i++
    return t
  }
}

function expect(c: Cursor, type: TokType, desc: string): Tok {
  const t = c.next()
  if (t.type !== type) throw new ExprError(`条件表达式语法错误：期望 ${desc}，实际为 '${t.text}'`)
  return t
}

function checkStaticWhitelist(field: string, allowed: string[]): void {
  if (allowed.length && !allowed.includes(field)) {
    throw new ExprError(`表达式字段[${field}]不在白名单内`)
  }
}

function parseValue(c: Cursor): unknown {
  const t = c.next()
  if (t.type !== 'VALUE') {
    throw new ExprError(`条件表达式语法错误：期望字面量值，实际为 '${t.text}'`)
  }
  return t.value
}

function parseComparison(c: Cursor, allowed: string[]): number {
  const fieldTok = c.next()
  if (fieldTok.type !== 'FIELD') {
    throw new ExprError(`条件表达式语法错误：期望字段名，实际为 '${fieldTok.text}'`)
  }
  const field = fieldTok.text
  checkStaticWhitelist(field, allowed)

  const opTok = c.next()
  if (opTok.type !== 'OP') {
    throw new ExprError(`字段[${field}]之后缺少合法算子（白名单：${javaSet(OPERATORS)}）`)
  }
  const operator = opTok.text

  if (operator === 'BETWEEN') {
    parseValue(c)
    expect(c, 'AND', 'AND')
    parseValue(c)
  } else if (operator === 'IN' || operator === 'NOT_IN') {
    expect(c, 'LBRACKET', "'['")
    if (c.peek().type !== 'RBRACKET') {
      parseValue(c)
      while (c.peek().type === 'COMMA') {
        c.next()
        parseValue(c)
      }
    }
    expect(c, 'RBRACKET', "']'")
  } else {
    parseValue(c)
  }
  return 1
}

function parsePrimary(c: Cursor, allowed: string[]): number {
  if (c.peek().type === 'LPAREN') {
    c.next()
    const inner = parseOr(c, allowed)
    expect(c, 'RPAREN', "')'")
    return inner + 1
  }
  return parseComparison(c, allowed)
}

function parseAnd(c: Cursor, allowed: string[]): number {
  let d = parsePrimary(c, allowed)
  while (c.peek().type === 'AND') {
    c.next()
    d = Math.max(d, parsePrimary(c, allowed) + 1)
  }
  return d
}

function parseOr(c: Cursor, allowed: string[]): number {
  let d = parseAnd(c, allowed)
  while (c.peek().type === 'OR') {
    c.next()
    d = Math.max(d, parseAnd(c, allowed) + 1)
  }
  return d
}

/**
 * 校验单条条件表达式。返回 `null` = 合法；否则返回错误文案（**与后端同句式**）。
 *
 * @param allowedFields 图 `vars` 声明的字段名；非空时启用静态白名单（与后端同）
 */
export function validateConditionExpr(expr: string, allowedFields: string[] = []): string | null {
  if (!expr || !expr.trim()) return '条件表达式不能为空'
  try {
    const c = new Cursor(tokenize(expr))
    const depth = parseOr(c, allowedFields)
    if (c.peek().type !== 'EOF') {
      throw new ExprError(`条件表达式存在无法解析的多余内容：'${c.peek().text}'`)
    }
    if (depth > MAX_DEPTH) throw new ExprError(`条件表达式嵌套过深（>${MAX_DEPTH}）`)
    return null
  } catch (e) {
    if (e instanceof ExprError) return e.message
    return (e as Error).message || '表达式非法'
  }
}

// ============================ 图遍历 ============================

/** 正向/反向 BFS。**起点必须字面量 `start`/`end`**（与后端硬编码一致） */
function bfs(nodes: WfNode[], startKey: string, forward: boolean): Set<string> {
  const byKey = new Map(nodes.map((n) => [n.key, n]))
  const visited = new Set<string>()
  if (!byKey.has(startKey)) return visited
  const queue: string[] = [startKey]
  visited.add(startKey)
  while (queue.length) {
    const key = queue.shift() as string
    const nxt: string[] = forward
      ? successors(byKey.get(key))
      : nodes.filter((n) => successors(n).includes(key)).map((n) => n.key)
    for (const nx of nxt) {
      if (nx && byKey.has(nx) && !visited.has(nx)) {
        visited.add(nx)
        queue.push(nx)
      }
    }
  }
  return visited
}

/** DFS 找环，返回环上节点 key（无环返回 null）。覆盖自环。 */
export function findCycle(nodes: WfNode[]): string | null {
  const byKey = new Map(nodes.map((n) => [n.key, n]))
  const visiting = new Set<string>()
  const done = new Set<string>()
  let hit: string | null = null

  const walk = (key: string): boolean => {
    if (done.has(key)) return false
    if (visiting.has(key)) {
      hit = key
      return true
    }
    visiting.add(key)
    for (const nx of successors(byKey.get(key))) {
      if (nx && byKey.has(nx) && walk(nx)) return true
    }
    visiting.delete(key)
    done.add(key)
    return false
  }

  for (const n of byKey.keys()) {
    if (walk(n)) return hit ?? n
  }
  return null
}

// ============================ 主校验 ============================

interface Ctx {
  nodes: WfNode[]
  byKey: Map<string, WfNode>
  issues: WfIssue[]
}

function push(ctx: Ctx, rule: string, message: string, loc?: { nodeKey?: string; edge?: { from: string; to: string } }) {
  ctx.issues.push({ rule, message, severity: 'error', ...loc })
}

/** 节点在数组中的序号标签（与后端 `第 N 个节点` 一致） */
function label(ctx: Ctx, i: number): string {
  return `第 ${i + 1} 个节点`
}

/**
 * 校验整图。返回按后端顺序排列的 issue 列表；空数组 = 通过。
 *
 * @param nodes 当前画布节点（`next`/`branches` 为真相源，`edges` 已由派生保证一致）
 */
export function validateGraph(nodes: WfNode[]): WfIssue[] {
  const byKey = new Map<string, WfNode>()
  const ctx: Ctx = { nodes, byKey, issues: [] }

  // —— ① key/type（按数组序，对齐后端 for-over-nodes）——
  for (let i = 0; i < nodes.length; i++) {
    const node = nodes[i]
    if (!node) {
      push(ctx, 'R8', `${label(ctx, i)}不能为空`)
      continue
    }
    if (!node.key || !node.key.trim()) {
      push(ctx, 'R8', `${label(ctx, i)}缺少节点 key`)
      continue
    }
    if (byKey.has(node.key)) {
      push(ctx, 'R8', `节点 key 重复：${node.key}`, { nodeKey: node.key })
    } else {
      byKey.set(node.key, node)
    }
    if (!node.type) {
      push(ctx, 'R9', `节点[${node.key}]缺少类型(type)`, { nodeKey: node.key })
    } else if (!(WF_NODE_TYPES as readonly string[]).includes(node.type)) {
      push(ctx, 'R9', `节点[${node.key}]类型非法：${node.type}，白名单 ${NODE_TYPES_TEXT}`, {
        nodeKey: node.key
      })
    }
  }

  // —— ② 唯一 start / end ——
  const starts = nodes.filter((n) => n && n.type === 'start').length
  const ends = nodes.filter((n) => n && n.type === 'end').length
  if (starts !== 1) push(ctx, 'R10', `流程图必须且只能有一个 start 节点，实际 ${starts} 个`)
  if (ends !== 1) push(ctx, 'R10', `流程图必须且只能有一个 end 节点，实际 ${ends} 个`)

  // —— ③ 逐节点语义（按 key 首次出现序）——
  for (const node of byKey.values()) {
    switch (node.type) {
      case 'countersign':
        validateCounterSign(ctx, node)
        validateNextExistence(ctx, node)
        break
      case 'condition':
        validateCondition(ctx, node)
        break
      case 'end':
        if (node.next && node.next.trim()) {
          push(ctx, 'R15', `end 节点[${node.key}]不应有 next`, { nodeKey: node.key })
        }
        break
      default:
        validateNextExistence(ctx, node)
        break
    }
    if (node.type === 'start' && node.assignee) {
      push(ctx, 'R11', `start 节点[${node.key}]不应配置处理人`, { nodeKey: node.key })
    }
    if (node.type === 'approve' || node.type === 'countersign' || node.type === 'cc') {
      validateAssignee(ctx, node)
    }
  }

  // —— ④ edges 引用完整性（derived 边天然存在，此处防御脏 next/branches）——
  for (const n of byKey.values()) {
    for (const to of successors(n)) {
      if (!to || !byKey.has(to)) {
        push(ctx, 'R16', `连线 to 指向不存在的节点：${to ?? '(空)'}`, { edge: { from: n.key, to: to ?? '' } })
      }
    }
  }

  // —— ⑤ 连通性（仅 starts==1 && ends==1）——
  if (starts === 1 && ends === 1) {
    const fromStart = bfs(nodes, START_KEY, true)
    const toEnd = bfs(nodes, END_KEY, false)
    for (const node of nodes) {
      if (!node || !node.key) continue
      if (!fromStart.has(node.key)) {
        push(ctx, 'R17', `节点[${node.key}]从 start 不可达`, { nodeKey: node.key })
      }
      if (!toEnd.has(node.key)) {
        push(ctx, 'R17', `节点[${node.key}]无法到达 end`, { nodeKey: node.key })
      }
    }
  }

  // —— ⑥ 无环（仅 starts==1）——
  if (starts === 1) {
    const cycleAt = findCycle(nodes)
    if (cycleAt) {
      push(ctx, 'R18', `流程图存在环（节点[${cycleAt}]处在环上）`, { nodeKey: cycleAt })
    }
  }

  // —— F 组：前端结构规则（后端不校验，画布必须拦）——
  validateStructure(nodes, byKey, ctx)

  return ctx.issues
}

function validateCounterSign(ctx: Ctx, node: WfNode) {
  const cs: WfCounterSign | null | undefined = node.countersign
  if (!cs) {
    push(ctx, 'R13', `会签节点[${node.key}]缺少 countersign 配置`, { nodeKey: node.key })
    return
  }
  if (!cs.mode || !(WF_COUNTERSIGN_MODES as readonly string[]).includes(cs.mode)) {
    push(ctx, 'R13', `会签节点[${node.key}]mode 非法：${cs.mode}，白名单 ${MODES_TEXT}`, {
      nodeKey: node.key
    })
    return
  }
  if (cs.mode === 'ratio') {
    if (cs.ratio == null || !Number.isFinite(cs.ratio)) {
      push(ctx, 'R13', `会签节点[${node.key}]mode=ratio 必须指定 ratio`, { nodeKey: node.key })
    } else if (!(cs.ratio > 0 && cs.ratio <= 1)) {
      // 区间 (0,1]：0 与 1 之外拒；1 合法
      push(ctx, 'R13', `会签节点[${node.key}]ratio 必须落在 (0,1]，实际 ${String(cs.ratio)}`, {
        nodeKey: node.key
      })
    }
  }
}

function validateCondition(ctx: Ctx, node: WfNode) {
  const cond: WfCondition | null | undefined = node.condition
  if (!cond) {
    push(ctx, 'R14', `条件节点[${node.key}]缺少 condition 配置`, { nodeKey: node.key })
    return
  }
  if (!cond.default || !cond.default.trim()) {
    push(ctx, 'R14', `条件节点[${node.key}]必须配置 default 分支`, { nodeKey: node.key })
  } else if (!ctx.byKey.has(cond.default)) {
    push(ctx, 'R14', `条件节点[${node.key}]default 指向不存在的节点：${cond.default}`, {
      nodeKey: node.key,
      edge: { from: node.key, to: cond.default }
    })
  }
  if (node.next && node.next.trim()) {
    push(ctx, 'R14', `条件节点[${node.key}]应走 branches，不应同时配置 next`, { nodeKey: node.key })
  }
  const branches = cond.branches ?? []
  if (!branches.length) {
    push(ctx, 'R14', `条件节点[${node.key}]至少需要一个分支`, { nodeKey: node.key })
    return
  }
  for (let i = 0; i < branches.length; i++) {
    const b = branches[i]
    const lb = `条件节点[${node.key}]第 ${i + 1} 个分支`
    if (!b) {
      push(ctx, 'R14', `${lb}为空`, { nodeKey: node.key })
      continue
    }
    if (!b.expr || !b.expr.trim()) {
      push(ctx, 'R14', `${lb}缺少表达式(expr)`, { nodeKey: node.key })
    } else {
      // R19：表达式语法（算子/字符/深度/字段白名单）
      const err = validateConditionExpr(b.expr)
      if (err) push(ctx, 'R19', `${lb}表达式非法：${err}`, { nodeKey: node.key })
    }
    if (!b.target || !b.target.trim()) {
      push(ctx, 'R14', `${lb}缺少目标(target)`, { nodeKey: node.key })
    } else if (!ctx.byKey.has(b.target)) {
      push(ctx, 'R14', `${lb}target 指向不存在的节点：${b.target}`, {
        nodeKey: node.key,
        edge: { from: node.key, to: b.target }
      })
    }
  }
}

function validateAssignee(ctx: Ctx, node: WfNode) {
  const a = node.assignee
  if (!a) {
    // 后端：`if (!"cc".equals(nodeType)) errors.add(...)` ⇒ **cc 无处理人不报错**
    if (node.type !== 'cc') {
      push(ctx, 'R12', `节点[${node.key}]缺少处理人(assignee)`, { nodeKey: node.key })
    }
    return
  }
  const t = a.type as WfAssigneeType
  if (!t || !(WF_ASSIGNEE_TYPES as readonly string[]).includes(t)) {
    push(ctx, 'R12', `节点[${node.key}]处理人类型非法：${t}，白名单 ${ASSIGNEE_TYPES_TEXT}`, {
      nodeKey: node.key
    })
    return
  }
  if ((t === 'user' || t === 'role') && (a.value == null || !Number.isFinite(a.value))) {
    push(ctx, 'R12', `节点[${node.key}]处理人类型 ${t} 必须指定 value`, { nodeKey: node.key })
  }
}

function validateNextExistence(ctx: Ctx, node: WfNode) {
  if (node.next && node.next.trim() && !ctx.byKey.has(node.next)) {
    push(ctx, 'R15', `节点[${node.key}]next 指向不存在的节点：${node.next}`, {
      nodeKey: node.key,
      edge: { from: node.key, to: node.next }
    })
  }
}

/**
 * F 组结构规则。这些后端**不查**（`edges` 只查引用完整性），但画布必须拦：
 * 否则可以画出「start 有入边 / end 有出边 / 双出边」的图，语义在引擎里落不了地。
 */
function validateStructure(nodes: WfNode[], byKey: Map<string, WfNode>, ctx: Ctx) {
  const outDegree = new Map<string, Array<{ from: string; to: string }>>()
  const inbound: Array<{ from: string; to: string }> = []
  for (const n of byKey.values()) {
    for (const to of successors(n)) {
      if (!to || !byKey.has(to)) continue
      const e = { from: n.key, to }
      outDegree.set(n.key, [...(outDegree.get(n.key) ?? []), e])
      inbound.push(e)
    }
  }

  // F1 start 不得有入边
  for (const e of inbound.filter((x) => x.to === START_KEY)) {
    if (byKey.has(START_KEY)) {
      push(ctx, 'F1', `start 节点不可有入边（来自 [${e.from}]）`, { edge: e, nodeKey: START_KEY })
    }
  }
  // F2 end 不得有出边
  for (const e of outDegree.get(END_KEY) ?? []) {
    if (byKey.has(END_KEY)) {
      push(ctx, 'F2', `end 节点不可有出边（指向 [${e.to}]）`, { edge: e, nodeKey: END_KEY })
    }
  }
  // F3 重复边 —— 判据：**同源 + 同目标 + 同类**（类 = expr / default）
  //
  // `exprA→X` + `exprB→X`：两个条件分支撞同一目标 → 硬拦（用户无法区分走哪条）
  // `expr →X` + `default→X`：语义不同（命中 vs 兜底）→ **不算重复**，只出一条软提示
  // 两条 default 同目标：`default` 是单值字段，本不该出现 → 防御性断言（单测覆盖，不在此处）
  const seenGeneral = new Set<string>()
  for (const n of byKey.values()) {
    if (n.type === 'condition' && n.condition) {
      const exprSeen = new Set<string>()
      for (const b of n.condition.branches ?? []) {
        const to = b.target
        if (!to) continue
        if (exprSeen.has(to)) {
          push(ctx, 'F3', '两个条件分支指向同一节点，请合并条件或改目标', {
            edge: { from: n.key, to }
          })
        }
        exprSeen.add(to)
      }
      // 软提示：按 condition 节点计一次，**不进 errors[]**（severity=warn）
      const def = n.condition.default
      if (def && exprSeen.has(def)) {
        ctx.issues.push({
          rule: 'F3',
          severity: 'warn',
          message: '默认分支与某条件分支指向同一节点：命中走条件分支，未命中走默认',
          edge: { from: n.key, to: def }
        })
      }
      continue
    }
    for (const to of successors(n)) {
      const id = `${n.key}->${to}`
      if (seenGeneral.has(id)) {
        push(ctx, 'F3', `存在重复连线：${n.key}→${to}`, { edge: { from: n.key, to } })
      }
      seenGeneral.add(id)
    }
  }
  // F4 出度：approve/countersign/cc 单出（next 是单值）；condition 多出走 branches
  // 入度不限：多路汇合（多个节点指向同一审批节点）是合法形状，后端不做入度校验
  for (const n of byKey.values()) {
    const outN = outDegree.get(n.key)?.length ?? 0
    if ((n.type === 'approve' || n.type === 'countersign' || n.type === 'cc') && outN > 1) {
      push(ctx, 'F4', `${n.type} 节点[${n.key}]只能有 1 条出边，实际 ${outN} 条`, { nodeKey: n.key })
    }
  }
  // F5 condition 每条出边须有 expr 或 default
  for (const n of byKey.values()) {
    if (n.type !== 'condition' || !n.condition) continue
    const outs = successors(n)
    if (!outs.length) continue
    for (const to of outs) {
      const isDefault = n.condition.default === to
      const hasBranch = (n.condition.branches ?? []).some((b) => b.target === to)
      if (!isDefault && !hasBranch) {
        push(ctx, 'F5', `条件节点[${n.key}]的出边 ${n.key}→${to} 既不是分支也不是 default`, {
          nodeKey: n.key,
          edge: { from: n.key, to }
        })
      }
      if (hasBranch) {
        const b = (n.condition.branches ?? []).find((x) => x.target === to)
        if (b && (!b.expr || !b.expr.trim())) {
          push(ctx, 'F5', `条件节点[${n.key}]的出边 ${n.key}→${to} 缺少表达式(expr)`, {
            nodeKey: n.key,
            edge: { from: n.key, to }
          })
        }
      }
    }
  }
  // F6 至少 1 个审批节点（v1 双写硬约束：nodeJson 至少要 1 个节点）
  const approvable = nodes.filter((n) => n && (n.type === 'approve' || n.type === 'countersign')).length
  if (!approvable) {
    push(
      ctx,
      'F6',
      '因 v1 兼容需要（v1 双写要求至少 1 个审批节点），请添加审批节点后再保存；此限制在 M3 双写退役后解除'
    )
  }
}

// ============================ 连线即时校验 ============================

/**
 * 连线即时校验（拖拽落边前调用）。与 `validateGraph` 共用同一套 `successors` 语义，
 * 保证「连线时拒」与「保存时拒」不出现两套规则。
 *
 * @returns 拒绝原因文案；`null` = 允许
 */
export function checkConnect(nodes: WfNode[], fromKey: string, toKey: string, branchHint?: 'branch' | 'default'): string | null {
  const byKey = new Map(nodes.map((n) => [n.key, n]))
  const from = byKey.get(fromKey)
  const to = byKey.get(toKey)
  if (!from || !to) return '连线节点不存在'
  if (fromKey === toKey) return `不允许自环：${fromKey}→${toKey}`
  if (from.type === 'end') return 'end 节点不可有出边'
  if (to.type === 'start') return 'start 节点不可有入边'
  // 重复判据同类化（与 F3 同口径）：
  //   expr↔expr 同目标 = 重复（硬拦）；expr 与 default 同目标 = 合法（命中 vs 兜底）
  if (from.type === 'condition') {
    const cond = from.condition ?? { branches: [], default: '' }
    if (branchHint === 'default') {
      if (cond.default === toKey) return `重复连线：${fromKey}→${toKey}`
    } else if ((cond.branches ?? []).some((b) => b.target === toKey)) {
      return '两个条件分支指向同一节点，请合并条件或改目标'
    }
  } else if (successors(from).includes(toKey)) {
    return `重复连线：${fromKey}→${toKey}`
  }

  // 出边上限：approve/countersign/cc 单出；condition 多出（走 branches）
  if (from.type !== 'condition' && successors(from).length >= 1) {
    return `${from.type} 节点[${fromKey}]只能有 1 条出边`
  }
  if (from.type === 'condition' && !branchHint) {
    return '条件节点的出边必须作为「分支」或「默认分支」连接'
  }
  // 入边不做限制：多路汇合（分支重新合并到同一节点）合法，后端不校验入度

  // 防环：把这条暂定边加上后做 DFS
  const probe: WfNode[] = nodes.map((n) => {
    if (n.key !== fromKey) return n
    if (n.type === 'condition') {
      const cond = n.condition ?? { branches: [], default: '' }
      return branchHint === 'default'
        ? { ...n, condition: { ...cond, default: toKey } }
        : { ...n, condition: { ...cond, branches: [...cond.branches, { expr: '', target: toKey }] } }
    }
    return { ...n, next: toKey }
  })
  const cycle = findCycle(probe)
  if (cycle) return `连线会形成环（节点[${cycle}]处在环上）：${fromKey}→${toKey}`
  return null
}
