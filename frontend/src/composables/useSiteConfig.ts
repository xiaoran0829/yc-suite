import { reactive } from 'vue'
import { publicConfig } from '@/api/config'

/**
 * 站点配置（企业名称/Logo/主题色）。
 *
 * <p>应用启动与登录成功后各调用一次 {@link loadSiteConfig}，
 * 把配置注入 CSS 变量、标题、favIcon。客户在「系统设置」改完，刷新即生效。</p>
 */
const state = reactive<Record<string, string>>({
  'site.name': '慧淞协同',
  'site.short_name': 'YCS',
  'site.logo': '',
  'site.favicon': '',
  'site.copyright': '',
  'site.icp': '',
  'theme.primary': '#4F46E5',
  'theme.mode': 'light',
  'theme.radius': '12',
  'theme.sidebar_width': '224',
  'theme.font_size': '14',
  'login.title': '',
  'login.subtitle': '',
  'login.bg': '',
  'login.notice': ''
})

let loaded = false

function applyToDom() {
  const root = document.documentElement
  const primary = state['theme.primary'] || '#4F46E5'
  root.style.setProperty('--primary', primary)
  root.style.setProperty('--primary-soft', hexToSoft(primary))
  root.style.setProperty('--radius-card', (state['theme.radius'] || '12') + 'px')
  root.style.setProperty('--sidebar-w', (state['theme.sidebar_width'] || '224') + 'px')
  root.style.setProperty('--font-base', (state['theme.font_size'] || '14') + 'px')
  root.setAttribute('data-theme', state['theme.mode'] || 'light')

  document.title = state['site.name'] || '慧淞协同'

  const fav = state['site.favicon']
  if (fav) {
    let link = document.querySelector("link[rel='icon']") as HTMLLinkElement | null
    if (!link) {
      link = document.createElement('link')
      link.rel = 'icon'
      document.head.appendChild(link)
    }
    link.href = fav
  }
}

/** 主色转浅色版（用于选中态背景） */
function hexToSoft(hex: string) {
  const m = hex.replace('#', '')
  if (m.length !== 6) return '#EEF0FF'
  const r = parseInt(m.slice(0, 2), 16)
  const g = parseInt(m.slice(2, 4), 16)
  const b = parseInt(m.slice(4, 6), 16)
  const mix = (c: number) => Math.round(c + (255 - c) * 0.9)
  return '#' + [mix(r), mix(g), mix(b)].map((v) => v.toString(16).padStart(2, '0')).join('')
}

export async function loadSiteConfig(force = false) {
  if (loaded && !force) return state
  try {
    const cfg = await publicConfig()
    Object.keys(cfg || {}).forEach((k) => {
      const v = (cfg as any)[k]
      if (v !== undefined && v !== null && v !== '') state[k] = v
    })
    loaded = true
    applyToDom()
  } catch {
    // 未登录或接口异常时用默认值，不影响页面渲染
    applyToDom()
  }
  return state
}

export function useSiteConfig() {
  return state
}
