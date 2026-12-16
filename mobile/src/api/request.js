// 移动端统一请求封装（uni-app：APP / 微信小程序 / H5 同一套）。
//
// 职责：
//   1) BASE_URL 可配，不硬编码域名（优先级见 getBaseUrl）；
//   2) 统一响应判定 —— 同时兼容两种后端口径：
//        · 现行：HTTP 200 + body.code（业务码，鉴权/业务失败都塞在 body.code）；
//        · 批二#2 起：鉴权 401/403、路由 404/405、兜底 500 改真 HTTP 状态码；
//      判定：HTTP 2xx 且 body.code===200 才算成功；错误码取「body.code 优先，其次 HTTP 状态码」。
//   3) 统一 401：清登录态 → 回登录页（当前请求确实带着 token 时才判定为「登录过期」，
//      否则原样提示服务端文案，避免「账号或密码错误」被误报成「登录已过期」）。
//
// 约定与后端一致：响应体 { code, msg, data, traceId }；分页 data={ total,pageNum,pageSize,rows }。

// ---------- 登录态存储键 ----------
const TOKEN_KEY = 'yc_token'
const REFRESH_KEY = 'yc_refresh_token'
const UID_KEY = 'yc_user_id'
const NICK_KEY = 'yc_nickname'
// 运行时覆盖 BASE_URL（联调用）：uni.setStorageSync('yc_base_url', 'https://xxx/api/v1')
const BASE_KEY = 'yc_base_url'

// ---------- BASE_URL：平台兜底（联调前请用 env 或运行时覆盖，勿依赖占位域名）----------
let PLATFORM_FALLBACK = 'https://yc.huisong.local/api/v1'
// #ifdef H5
PLATFORM_FALLBACK = '/api/v1' // H5 与后端同域，交给 Nginx / 开发代理
// #endif

/** 构建期环境变量（uni-app CLI/Vite：.env 里 VITE_API_BASE_URL=...）。非 Vite 环境安全兜底。 */
// 注意：必须写成 import.meta.env.VITE_API_BASE_URL 的**完整字面量**，
// Vite 才会在构建期静态替换；经变量间接引用（如 const m=import.meta）不会被替换。
function envBaseUrl() {
  try {
    return import.meta.env.VITE_API_BASE_URL || ''
  } catch (e) {
    return ''
  }
}

/** BASE_URL 解析：运行时覆盖 > 构建期 env > 平台兜底；统一去尾部斜杠。 */
export function getBaseUrl() {
  let base = ''
  try {
    base = String(uni.getStorageSync(BASE_KEY) || '').trim()
  } catch (e) {
    base = ''
  }
  base = base || envBaseUrl() || PLATFORM_FALLBACK
  return String(base).replace(/\/+$/, '')
}

/** 供界面/调试展示（静态快照，不随运行时覆盖变化）。 */
export const BASE_URL = getBaseUrl()

// ---------- 登录态 ----------
export function getToken() {
  try {
    return uni.getStorageSync(TOKEN_KEY) || ''
  } catch (e) {
    return ''
  }
}

export function hasToken() {
  return !!getToken()
}

/** 登录成功后落库（token + 用户信息，供「我的」页与后续请求使用）。 */
export function setAuth(data) {
  const d = data || {}
  if (d.accessToken) uni.setStorageSync(TOKEN_KEY, d.accessToken)
  if (d.refreshToken) uni.setStorageSync(REFRESH_KEY, d.refreshToken)
  if (d.userId != null) uni.setStorageSync(UID_KEY, d.userId)
  if (d.nickname != null) uni.setStorageSync(NICK_KEY, d.nickname)
}

/** 清除登录态（401 / 退出登录共用）。 */
export function clearAuth() {
  ;[TOKEN_KEY, REFRESH_KEY, UID_KEY, NICK_KEY].forEach((k) => {
    try {
      uni.removeStorageSync(k)
    } catch (e) {
      /* ignore */
    }
  })
}

export function getUser() {
  return {
    userId: uni.getStorageSync(UID_KEY) || '',
    nickname: uni.getStorageSync(NICK_KEY) || ''
  }
}

// ---------- 401 跳登录（并发去抖，避免多个请求同时触发多次 reLaunch）----------
let redirecting = false

function toLogin() {
  clearAuth()
  if (redirecting) return
  redirecting = true
  setTimeout(() => {
    redirecting = false
  }, 1500)
  uni.reLaunch({ url: '/pages/login/index' })
}

function defaultMsg(httpCode, code) {
  const c = code || httpCode
  if (c === 401) return '登录已过期，请重新登录'
  if (c === 403) return '无权限访问'
  if (c === 404) return '接口不存在'
  if (c === 405) return '请求方法不支持'
  if (c >= 500) return '系统繁忙，请稍后重试'
  return '请求失败'
}

function makeError(code, msg) {
  const err = new Error(msg || '请求失败')
  err.code = code
  return err
}

function toast(title) {
  uni.showToast({ title, icon: 'none' })
}

/**
 * 统一请求。
 * @param {string} method GET/POST/PUT/DELETE
 * @param {string} url    以 / 开头，相对 BASE_URL（如 /wf/tasks/todo）
 * @param {object} data   GET 走 query、其余走 body（uni.request 自动处理）
 * @param {object} opts   { timeout, silent }  silent=true 时不弹 toast（调用方自行处理）
 */
function request(method, url, data, opts) {
  const o = opts || {}
  const token = getToken()
  return new Promise((resolve, reject) => {
    uni.request({
      url: getBaseUrl() + url,
      method,
      data,
      timeout: o.timeout || 15000,
      header: {
        'Content-Type': 'application/json',
        Authorization: 'Bearer ' + token
      },
      success: (res) => {
        const http = res.statusCode || 0
        const body = res.data && typeof res.data === 'object' ? res.data : {}
        // 错误码：body.code 优先（现行口径），无 body.code 时退回 HTTP 状态码（批二#2 真状态码口径）
        const code = body.code != null ? body.code : http

        if (http >= 200 && http < 300 && code === 200) {
          resolve(body.data)
          return
        }

        if (code === 401) {
          if (token) {
            // 带着 token 仍 401 → 登录过期，清态回登录
            if (!o.silent) toast('登录已过期，请重新登录')
            toLogin()
          } else if (!o.silent) {
            // 未带 token（如登录页账号密码错）→ 原样提示服务端文案
            toast(body.msg || defaultMsg(http, code))
          }
          reject(makeError(401, body.msg || '登录已过期，请重新登录'))
          return
        }

        const msg = body.msg || defaultMsg(http, code)
        if (!o.silent) toast(msg)
        reject(makeError(code, msg))
      },
      fail: (err) => {
        if (!o.silent) toast('网络异常，请检查网络')
        reject(makeError(-1, '网络异常'))
      }
    })
  })
}

export function get(url, params, opts) {
  return request('GET', url, params, opts)
}

export function post(url, data, opts) {
  return request('POST', url, data, opts)
}

export function put(url, data, opts) {
  return request('PUT', url, data, opts)
}

export function del(url, data, opts) {
  return request('DELETE', url, data, opts)
}

export default request
