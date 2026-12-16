/* 慧淞协同 · Service Worker
 * 策略：
 *  - 页面导航：网络优先，失败时回退缓存（离线壳）
 *  - 静态资源（/assets/）：缓存优先，带 hash 文件名可安全长缓存
 *  - 接口请求（/api/）：不缓存，直连网络
 * 版本变化时清掉旧缓存
 */
const CACHE = 'yc-shell-v1'
const SHELL = ['/', '/index.html', '/manifest.webmanifest']

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE).then((c) => c.addAll(SHELL).catch(() => {})).then(() => self.skipWaiting())
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  )
})

self.addEventListener('fetch', (event) => {
  const req = event.request
  const url = new URL(req.url)

  // 跨域、非 GET、接口请求：直接走网络，不缓存
  if (req.method !== 'GET') return
  if (url.origin !== self.location.origin) return
  if (url.pathname.startsWith('/api/')) return

  // 页面导航：网络优先，离线回退缓存壳
  if (req.mode === 'navigate') {
    event.respondWith(
      fetch(req).then((res) => {
        const copy = res.clone()
        caches.open(CACHE).then((c) => c.put('/index.html', copy)).catch(() => {})
        return res
      }).catch(() => caches.match('/index.html'))
    )
    return
  }

  // 静态资源：缓存优先
  if (url.pathname.startsWith('/assets/') || url.pathname.startsWith('/icons/')) {
    event.respondWith(
      caches.match(req).then((hit) =>
        hit || fetch(req).then((res) => {
          const copy = res.clone()
          caches.open(CACHE).then((c) => c.put(req, copy)).catch(() => {})
          return res
        }).catch(() => hit)
      )
    )
  }
})
