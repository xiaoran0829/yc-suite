import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'

// uni-app(Vue3) CLI 构建配置（APP / 微信小程序 / H5 同源一套码）。
// 说明：manifest.json / pages.json 位于 src/（uni CLI 默认输入目录）。
export default defineConfig({
  plugins: [uni()]
})
