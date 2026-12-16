// 生成预览二维码（备选交付：若体验版不可用，预览码可在手机打开——需扫码者是开发者/体验者）。
// 参数一律走 env；密钥仅走 ~/.openclaw/secrets/yc-miniapp/，绝不入仓/入日志。
// DRY_RUN=1 干跑：仅校验参数/私钥可加载，不生成二维码。
import path from 'node:path'
import fs from 'node:fs'
import crypto from 'node:crypto'
import ci from 'miniprogram-ci'

const PROJECT_PATH = process.env.PROJECT_PATH || path.resolve(process.cwd(), 'dist/build/mp-weixin')
const KEY_PATH = process.env.PRIVATE_KEY_PATH || path.join(process.env.HOME || '', '.openclaw/secrets/yc-miniapp/private.key')
if (!process.env.WX_APPID) { console.error('[preview] 缺少 WX_APPID'); process.exit(1) }
if (!fs.existsSync(KEY_PATH)) { console.error('[preview] 密钥文件不存在：', KEY_PATH); process.exit(1) }
if (process.env.DRY_RUN === '1') {
  try { crypto.createPrivateKey(fs.readFileSync(KEY_PATH, 'utf8')) }
  catch (e) { console.error('[dry] 私钥无法加载：' + e.message); process.exit(1) }
  console.log(`[dry] 校验通过：appid=***${process.env.WX_APPID.slice(-4)} project=${PROJECT_PATH} key=OK（未生成二维码）`)
  process.exit(0)
}

const project = new ci.Project({
  appid: process.env.WX_APPID,
  type: 'miniProgram',
  projectPath: PROJECT_PATH,
  privateKeyPath: KEY_PATH,
  ignores: ['node_modules/**/*']
})

const dest = process.env.QR_OUT || path.resolve(process.cwd(), 'preview-qr.png')
console.log('[preview] building...')
const r = await ci.preview({
  project,
  desc: '预览：W01 移动审批',
  setting: { es6: true, minify: true, urlCheck: false },
  qrcodeFormat: 'image',
  qrcodeOutputDest: dest,
  onProgressUpdate: (...a) => {
    const s = a.filter((x) => typeof x !== 'object').join(' ')
    if (s) console.log('[p]', s)
  }
})
console.log('[preview] PREVIEW_OK dest=' + dest, JSON.stringify(r))
