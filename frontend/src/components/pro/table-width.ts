/**
 * 标准列宽映射。
 *
 * 105 个列原来靠人肉约定「状态100 操作200 日期140 金额130 编号150」，
 * 没人能保证下一个页面照做。这里把口径变成代码：页面用 kind 声明，
 * ProTable 自动套宽度；只有 custom 才允许手写 px。
 */
export type ColumnKind = 'status' | 'actions' | 'date' | 'amount' | 'code' | 'text' | 'custom'

export const TABLE_WIDTH: Record<Exclude<ColumnKind, 'text' | 'custom'>, number> = {
  status: 100,
  actions: 250,
  date: 140,
  amount: 130,
  code: 150
}

/** 一列在移动端卡片里的角色 */
export type CardRole = 'title' | 'status' | 'summary' | 'meta' | 'hidden'

export interface ProColumn<T = Record<string, unknown>> {
  /** 字段名 */
  key: string
  label: string
  kind?: ColumnKind
  /** 手写宽度（仅 custom/text 建议使用） */
  width?: number
  minWidth?: number
  /** 值格式化（表格与卡片共用） */
  formatter?: (row: T) => string
  /** 移动端卡片角色，默认按 kind 推断 */
  card?: CardRole
}

/** 按 kind 推出列宽；没写 kind 时返回 undefined，交给 el-table 自适应 */
export function widthOf<T>(col: ProColumn<T>): number | undefined {
  if (col.width != null) return col.width
  if (col.kind && col.kind in TABLE_WIDTH) {
    return TABLE_WIDTH[col.kind as keyof typeof TABLE_WIDTH]
  }
  return undefined
}

/** 按 kind 推断移动端卡片角色：状态进右上角，日期/编号进元信息，其余当摘要 */
export function cardRoleOf<T>(col: ProColumn<T>): CardRole {
  if (col.card) return col.card
  switch (col.kind) {
    case 'status':
      return 'status'
    case 'date':
    case 'code':
      return 'meta'
    case 'actions':
      return 'hidden'
    default:
      return 'summary'
  }
}

/** 取单元格展示文本（卡片与表格共用同一套格式化） */
export function cellText<T>(col: ProColumn<T>, row: T): string {
  if (col.formatter) return col.formatter(row)
  const v = (row as unknown as Record<string, unknown>)[col.key]
  if (v == null || v === '') return '—'
  return String(v)
}
