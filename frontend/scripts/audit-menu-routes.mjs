#!/usr/bin/env node
/**
 * audit-menu-routes.mjs —— 菜单与前端页面映射审计
 *
 * 背景：43 个可见菜单里有 11 个 component 指向不存在的 .vue，
 *       用户点进去就是白屏，而且不报错、不告警。
 *       这类问题靠人工巡检永远会漏，必须变成 CI 门禁。
 *
 * 用法：
 *   node scripts/audit-menu-routes.mjs                  # 用内置的菜单清单（从库导出）
 *   node scripts/audit-menu-routes.mjs --sql FILE       # 从 SQL 导出文件解析（id\tname\tcomponent\tvisible）
 *   node scripts/audit-menu-routes.mjs --db             # 直接查库（需要 mysql 客户端与连接配置）
 *
 * 退出码：0 = 全部映射存在；1 = 有缺失（可接进 CI）
 */
import { existsSync, readFileSync } from 'node:fs'
import { execSync } from 'node:child_process'
import { resolve, dirname } from 'node:path'
import { fileURLToPath } from 'node:url'

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..')
const VIEWS = resolve(ROOT, 'src/views')

const args = process.argv.slice(2)
let rows = []

function parseTsv(text) {
  return text
    .split('\n')
    .map((l) => l.split('\t'))
    .filter((c) => c.length >= 3 && c[0] && /^\d+$/.test(c[0].trim()))
    .map((c) => ({ id: c[0].trim(), name: (c[1] || '').trim(), component: (c[2] || '').trim(), visible: (c[3] || '1').trim() }))
}

const sqlIdx = args.indexOf('--sql')
if (sqlIdx >= 0 && args[sqlIdx + 1]) {
  rows = parseTsv(readFileSync(args[sqlIdx + 1], 'utf8'))
} else if (args.includes('--db')) {
  const cnf = process.env.MYSQL_CNF || '/etc/mysql/debian.cnf'
  const db = process.env.YC_DB || 'yc_suite'
  const out = execSync(
    `sudo -n mysql --defaults-file=${cnf} --database=${db} -N -B -e ` +
      `"SELECT id,menu_name,component,visible FROM yc_sys_menu WHERE menu_type='C' AND component IS NOT NULL AND component<>'' ORDER BY id"`,
    { encoding: 'utf8' }
  )
  rows = parseTsv(out)
} else {
  const def = resolve(ROOT, 'scripts/menu-components.tsv')
  if (!existsSync(def)) {
    console.error('没有菜单数据源。请用 --sql <导出文件> 或 --db，或把导出放到 scripts/menu-components.tsv')
    process.exit(2)
  }
  rows = parseTsv(readFileSync(def, 'utf8'))
}

const missing = []
const ok = []
for (const r of rows) {
  const file = resolve(VIEWS, `${r.component}.vue`)
  if (existsSync(file)) ok.push(r)
  else missing.push(r)
}

console.log(`菜单总数：${rows.length}　映射存在：${ok.length}　缺失：${missing.length}`)

if (missing.length) {
  console.log('\n以下菜单的 component 找不到对应页面（点进去会是空白）：')
  for (const m of missing) {
    const tag = m.visible === '1' ? '可见 → 用户会踩到' : '已隐藏'
    console.log(`  [${tag}] id=${m.id}  ${m.name}  →  ${m.component}`)
  }
  const visibleMissing = missing.filter((m) => m.visible === '1')
  if (visibleMissing.length) {
    console.log(`\n其中 ${visibleMissing.length} 个是可见菜单，必须处理（补页面 / 改 component / 置 visible=0）。`)
    process.exit(1)
  }
  // 剩下的都是已隐藏的占位菜单，不影响用户，不阻断构建
  console.log('\n可见菜单全部有对应页面（其余缺失项已隐藏，不阻断）。')
  process.exit(0)
}

console.log('全部菜单都有对应页面 ✔')
process.exit(0)
