import { createSSRApp } from 'vue'
import App from './App.vue'
import { registerNavigationGuard } from '@/utils/navigate'

export function createApp() {
  // 全局导航拦截：未登录时任何页面跳转统一改跳登录页（FR-2.1）
  registerNavigationGuard()
  const app = createSSRApp(App)
  return { app }
}
