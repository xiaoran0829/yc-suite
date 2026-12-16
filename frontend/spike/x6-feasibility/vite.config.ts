import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

// spike 独立构建，与主应用完全隔离（主应用 vite 不包含本目录）
// SPIKE_BASELINE=1 时构建「仅 Vue 运行时」基线，用于对比 X6 体积增量
const baseline = process.env.SPIKE_BASELINE === '1'

export default defineConfig({
  plugins: [vue()],
  build: {
    outDir: baseline ? 'dist-baseline' : 'dist',
    sourcemap: false,
    rollupOptions: baseline ? { input: 'baseline.html' } : undefined
  }
})
