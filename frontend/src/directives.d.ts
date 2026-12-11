import type { vFormA11y } from '@/utils/a11y'

/**
 * 全局指令类型声明：在模板中使用 `v-form-a11y` 时供 vue-tsc 解析（main.ts 中注册）。
 */
declare module 'vue' {
  interface GlobalDirectives {
    vFormA11y: typeof vFormA11y
  }
}
