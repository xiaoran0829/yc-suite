import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import 'element-plus/dist/index.css'
// 设计 token → 全局视觉基线 → 响应式兜底（顺序不能反：后者覆盖前者）
import './styles/tokens.css'
import './styles/app.css'
import './styles/responsive.css'
import App from './App.vue'
import { loadSiteConfig } from '@/composables/useSiteConfig'
import router from './router'

// 启动时先拉站点配置（企业名/主题色），失败不影响渲染
loadSiteConfig()

const app = createApp(App)
app.use(createPinia())
app.use(router)
// 组件库统一中文，别在组件里一个个设 locale
app.use(ElementPlus, { locale: zhCn })
app.mount('#app')

// PWA：注册 Service Worker（离线壳 + 静态资源缓存）
if ('serviceWorker' in navigator) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {
      // 注册失败不影响正常使用
    })
  })
}
