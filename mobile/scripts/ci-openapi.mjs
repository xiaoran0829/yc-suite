// 微信小程序服务端 API 探针（在工具链机 /root/wx-ci 运行）。
// 用途：获取 access_token → 探测账号信息 / 体验版二维码 / 服务器域名配置。
// 只读为主；modify_domain 仅在显式子命令时执行。凭据走环境变量，别回显。
//
// 用法：
//   node ci-openapi.mjs token
//   node ci-openapi.mjs account
//   node ci-openapi.mjs qrcode [path]
//   node ci-openapi.mjs getdomain
//   node ci-openapi.mjs adddomain https://your-domain.example
import https from 'node:https'
import fs from 'node:fs'

const APPID = (process.env.WX_APPID || '').trim()
const SECRET = (process.env.WX_APPSECRET || '').trim()

function httpGet(url) {
  return new Promise((resolve, reject) => {
    https.get(url, (res) => {
      const chunks = []
      res.on('data', (c) => chunks.push(c))
      res.on('end', () => resolve({ status: res.statusCode, headers: res.headers, buf: Buffer.concat(chunks) }))
    }).on('error', reject)
  })
}

function httpPostJson(url, body) {
  return new Promise((resolve, reject) => {
    const data = Buffer.from(JSON.stringify(body))
    const u = new URL(url)
    const req = https.request(
      { hostname: u.hostname, path: u.pathname + u.search, method: 'POST', headers: { 'Content-Type': 'application/json', 'Content-Length': data.length } },
      (res) => {
        const chunks = []
        res.on('data', (c) => chunks.push(c))
        res.on('end', () => resolve({ status: res.statusCode, headers: res.headers, buf: Buffer.concat(chunks) }))
      }
    )
    req.on('error', reject)
    req.end(data)
  })
}

async function token() {
  if ((process.env.USE_STABLE || '') === '1') {
    const r = await httpPostJson('https://api.weixin.qq.com/cgi-bin/stable_token', {
      grant_type: 'client_credential',
      appid: APPID,
      secret: SECRET,
      force_refresh: false
    })
    const j = JSON.parse(r.buf.toString())
    if (!j.access_token) throw new Error(`stable_token fail ${j.errcode} ${j.errmsg}`)
    return j.access_token
  }
  const r = await httpGet(`https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=${APPID}&secret=${SECRET}`)
  const j = JSON.parse(r.buf.toString())
  if (!j.access_token) throw new Error(`token fail ${j.errcode} ${j.errmsg}`)
  return j.access_token
}

const cmd = process.argv[2] || 'account'

if (cmd === 'probe4') {
  const t = await token()
  const q1 = await httpGet(`https://api.weixin.qq.com/wxa/get_qrcode?access_token=${t}`)
  console.log('QR_NOPATH', (q1.headers['content-type'] || '') + ' ' + q1.buf.toString().slice(0, 200))
  const q2 = await httpGet(`https://api.weixin.qq.com/wxa/get_qrcode?access_token=${t}&path=${encodeURIComponent('pages/login/index')}`)
  console.log('QR_PATH', (q2.headers['content-type'] || '') + ' ' + q2.buf.toString().slice(0, 200))
  const dmGet = await httpGet(`https://api.weixin.qq.com/wxa/modify_domain?access_token=${t}&action=get`)
  console.log('DM_GET_METHOD', dmGet.buf.toString().slice(0, 200))
  process.exit(0)
}

if (cmd === 'probe2') {
  const t = await token()
  console.log('token prefix=' + t.slice(0, 8) + ' len=' + t.length + ' stable=' + (process.env.USE_STABLE || '0'))
  const pg = await httpGet(`https://api.weixin.qq.com/wxa/get_page?access_token=${t}`)
  console.log('WXA_GET_PAGE', pg.buf.toString().slice(0, 300))
  const dm = await httpPostJson(`https://api.weixin.qq.com/wxa/modify_domain?access_token=${t}`, { action: 'get' })
  console.log('WXA_MODIFY_DOMAIN_GET', dm.buf.toString())
  const qr = await httpGet(`https://api.weixin.qq.com/wxa/get_qrcode?access_token=${t}&path=${encodeURIComponent('pages/login/index')}`)
  console.log('WXA_QRCODE', (qr.headers['content-type'] || '') + ' ' + qr.buf.toString().slice(0, 200))
  const cat = await httpGet(`https://api.weixin.qq.com/wxa/get_category?access_token=${t}`)
  console.log('WXA_GET_CATEGORY', cat.buf.toString().slice(0, 300))
  process.exit(0)
}

if (cmd === 'probe') {
  // 单进程内：取token → 立刻验证 account / modify_domain / qrcode，隔离“跨进程覆盖”假设
  const t1 = await token()
  console.log('t1 prefix=' + t1.slice(0, 8) + ' len=' + t1.length)
  const acc = await httpGet(`https://api.weixin.qq.com/cgi-bin/account/getaccountbasicinfo?access_token=${t1}`)
  console.log('ACCOUNT', acc.buf.toString().slice(0, 200))
  const dm = await httpPostJson(`https://api.weixin.qq.com/wxa/modify_domain?access_token=${t1}`, { action: 'get' })
  console.log('MODIFY_DOMAIN_GET', dm.buf.toString())
  const qr = await httpGet(`https://api.weixin.qq.com/wxa/get_qrcode?access_token=${t1}&path=${encodeURIComponent('pages/login/index')}`)
  console.log('QRCODE', (qr.headers['content-type'] || '') + ' ' + qr.buf.toString().slice(0, 200))
  process.exit(0)
}

const at = await token()

if (cmd === 'token') {
  console.log('TOKEN_OK len=' + at.length)
} else if (cmd === 'account') {
  const r = await httpGet(`https://api.weixin.qq.com/cgi-bin/account/getaccountbasicinfo?access_token=${at}`)
  console.log(r.buf.toString())
} else if (cmd === 'getdomain') {
  const r2 = await httpPostJson(`https://api.weixin.qq.com/wxa/modify_domain?access_token=${at}`, { action: 'get' })
  console.log('GETDOMAIN', r2.buf.toString())
} else if (cmd === 'adddomain') {
  const domain = process.argv[3]
  if (!domain) throw new Error('need domain')
  const r = await httpPostJson(`https://api.weixin.qq.com/wxa/modify_domain?access_token=${at}`, {
    action: 'add',
    requestdomain: [domain],
    wsrequestdomain: [],
    uploaddomain: [domain],
    downloaddomain: [domain]
  })
  console.log('ADDDOMAIN', r.buf.toString())
} else if (cmd === 'qrcode') {
  const p = process.argv[3] || 'pages/login/index'
  const r = await httpGet(`https://api.weixin.qq.com/wxa/get_qrcode?access_token=${at}&path=${encodeURIComponent(p)}`)
  const ct = r.headers['content-type'] || ''
  if (ct.includes('image') || (r.buf[0] === 0x89 && r.buf[1] === 0x50)) {
    fs.writeFileSync('/root/wx-ci/experience-qr.png', r.buf)
    console.log('QRCODE_OK saved /root/wx-ci/experience-qr.png bytes=' + r.buf.length)
  } else {
    console.log('QRCODE_FAIL', r.buf.toString().slice(0, 400))
  }
} else {
  console.log('unknown cmd ' + cmd)
}
