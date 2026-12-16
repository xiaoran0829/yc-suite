// 构建前将微信小程序 AppID 注入 src/manifest.json（顶层 appid + mp-weixin.appid）。
//
// 由来：AppID 属环境配置，按纪律不入 git 历史 → 仓库内 manifest.json 保持 appid 为空，
//       构建时从环境或 gitignore 的 .env.local 读取并就地注入（脚本不回显该值）。
//
// 取值优先级：环境变量 WX_APPID / VITE_WX_APPID > .env.local 的 VITE_WX_APPID。
import fs from 'node:fs'
import path from 'node:path'

const root = process.cwd()
const envPath = path.join(root, '.env.local')

function fromEnvFile(key) {
  if (!fs.existsSync(envPath)) return ''
  const m = fs.readFileSync(envPath, 'utf8').match(new RegExp(`^\\s*${key}\\s*=\\s*(.+?)\\s*$`, 'm'))
  return m ? m[1].replace(/^["']|["']$/g, '').trim() : ''
}

const mfPath = path.join(root, 'src', 'manifest.json')
const mf = JSON.parse(fs.readFileSync(mfPath, 'utf8'))

// 本级 AppID 非密，已落位仓库内 manifest.json；环境变量优先级更高（按需覆盖）。
const appid = (
  process.env.WX_APPID ||
  process.env.VITE_WX_APPID ||
  fromEnvFile('VITE_WX_APPID') ||
  mf.appid ||
  (mf['mp-weixin'] && mf['mp-weixin'].appid) ||
  ''
).trim()

if (!appid) {
  console.error('[set-appid] 未提供 WX_APPID / VITE_WX_APPID，且 manifest 亦无 appid，中止（勿编造 AppID）。')
  process.exit(1)
}
mf.appid = appid
mf['mp-weixin'] = mf['mp-weixin'] || {}
mf['mp-weixin'].appid = appid
fs.writeFileSync(mfPath, JSON.stringify(mf, null, 2) + '\n')
console.log('[set-appid] 已注入 manifest.json（顶层 + mp-weixin.appid；值不回显、不入 git）')
