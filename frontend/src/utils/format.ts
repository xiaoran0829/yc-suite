/**
 * 展示层格式化工具（统一口径，避免各页面各写一份）。
 */

/** 金额：千分位 + 两位小数；空值/非法值回退 0.00 */
export function money(v?: number | string | null): string {
  const n = typeof v === 'string' ? Number(v) : v
  if (n == null || Number.isNaN(Number(n))) return '0.00'
  return Number(n).toLocaleString('zh-CN', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  })
}

/** 日期时间：仅保留到分钟（列表里秒没意义） */
export function shortTime(v?: string | null): string {
  return (v || '').slice(0, 16)
}

/** 日期：只留 YYYY-MM-DD */
export function dateOnly(v?: string | null): string {
  return (v || '').slice(0, 10)
}
