import { createApp } from 'vue'
import { createPinia } from 'pinia'
import ElementPlus from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import * as ElementPlusIconsVue from '@element-plus/icons-vue'
import 'element-plus/dist/index.css'

import App from './App.vue'
import router, { safeRedirect } from './router'
import { registerAuthFailureHandler } from './api/request'
import { vFormA11y } from './utils/a11y'
import './assets/main.css'

const app = createApp(App)

for (const [key, component] of Object.entries(ElementPlusIconsVue)) {
  app.component(key, component)
}

// 表单可访问性增强：必填/错误的 aria-required / aria-invalid / aria-describedby（FR-A11Y-03）。
app.directive('form-a11y', vFormA11y)

app.use(createPinia())
app.use(router)
app.use(ElementPlus, { locale: zhCn })

// 401 统一处理：清会话 → 跳登录并保留 redirect（用 router，避免整页刷新丢状态，D-12）。
registerAuthFailureHandler(() => {
  if (router.currentRoute.value.name === 'login') {
    return
  }
  const current = router.currentRoute.value.fullPath
  router.replace({ name: 'login', query: { redirect: safeRedirect(current) } })
})

// 全局兜底：未捕获异常不导致白屏（FR-ERR-04）。
app.config.errorHandler = (err, _instance, info) => {
  console.error('[app error]', info, err)
}

window.addEventListener('unhandledrejection', (event) => {
  // 仅记录，避免控制台出现未处理 rejection 告警（FR-FBK-07）。
  console.error('[unhandled rejection]', event.reason)
  event.preventDefault()
})

app.mount('#app')
