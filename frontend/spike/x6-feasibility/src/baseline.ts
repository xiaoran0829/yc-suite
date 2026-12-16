/**
 * spike 基线入口：仅 Vue 运行时（用于对比 X6 的体积增量）。
 */
import { createApp, h } from 'vue'

createApp({ render: () => h('div', 'baseline') }).mount('#app')
