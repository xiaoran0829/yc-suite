import { createSSRApp } from 'vue'
import App from './App.vue'

// uni-app Vue3 要求 createSSRApp，别改成 createApp
export function createApp() {
  const app = createSSRApp(App)
  return { app }
}
