// 微信小程序 CI 上传（在工具链机 /root/wx-ci 运行；miniprogram-ci 需已安装）。
//
// 凭据一律走环境变量/密钥文件，别硬编码、别 echo（纪律：凭据不入 git/日志/群）。
//   WX_APPID            必填
//   PRIVATE_KEY_PATH    上传密钥路径（默认 ~/.openclaw/secrets/yc-miniapp/private.key）
//   PROJECT_PATH        构建产物目录（默认 <mobile>/dist/build/mp-weixin）
//   VERSION / DESC      上传版本号/描述
//   DRY_RUN=1           干跑：仅校验参数/私钥可加载，不上传
import path from 'node:path'
import fs from 'node:fs'
import crypto from 'node:crypto'
import ci from 'miniprogram-ci'

const APPID = (process.env.WX_APPID || '').trim()
const PROJECT_PATH = process.env.PROJECT_PATH || path.resolve(process.cwd(), 'dist/build/mp-weixin')
const KEY = process.env.PRIVATE_KEY_PATH || path.join(process.env.HOME || '', '.openclaw/secrets/yc-miniapp/private.key')
const VERSION = process.env.VERSION || '1.0.0'
const DESC = process.env.DESC || '体验版：W01 移动审批（登录/待办/详情/我的）'

if (!APPID) {
  console.error('[ci] 缺少 WX_APPID')
  process.exit(1)
}
if (!fs.existsSync(path.join(PROJECT_PATH, 'project.config.json'))) {
  console.error('[ci] 产物目录缺少 project.config.json：', PROJECT_PATH)
  process.exit(1)
}
if (!fs.existsSync(KEY)) {
  console.error('[ci] 密钥文件不存在：', KEY)
  process.exit(1)
}

// 干跑：只校验（含私钥可加载性），不上传、不联网
if (process.env.DRY_RUN === '1') {
  try {
    crypto.createPrivateKey(fs.readFileSync(KEY, 'utf8'))
  } catch (e) {
    console.error('[dry] 私钥无法加载：' + e.message)
    process.exit(1)
  }
  console.log(`[dry] 校验通过：appid=***${APPID.slice(-4)} version=${VERSION} project=${PROJECT_PATH} key=OK（未上传）`)
  process.exit(0)
}

const project = new ci.Project({
  appid: APPID,
  type: 'miniProgram',
  projectPath: PROJECT_PATH,
  privateKeyPath: KEY,
  ignores: ['node_modules/**/*', '**/*.map']
})

console.log(`[ci] 上传中 appid=***${APPID.slice(-4)} version=${VERSION} path=${PROJECT_PATH}`)
const res = await ci.upload({
  project,
  version: VERSION,
  desc: DESC,
  setting: { es6: true, minify: true, urlCheck: false },
  onProgressUpdate: (...a) => {
    const s = a.filter((x) => typeof x !== 'object').join(' ')
    if (s) console.log('[progress]', s)
  }
})
console.log('[ci] UPLOAD_OK', JSON.stringify(res))
