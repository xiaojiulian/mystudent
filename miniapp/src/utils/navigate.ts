/**
 * 导航与鉴权门（FR-2.1 / FR-2.2）。
 * 小程序无 vue-router，因此三点冗余：App.vue onLaunch + 全局导航拦截器 + 页面级 ensureLoggedIn。
 */
import { clearSession, isLoggedIn } from '@/store/session'

export const LOGIN_PAGE = '/pages/login/index'
export const ATTENDANCE_PAGE = '/pages/attendance/index'
export const PROFILE_PAGE = '/pages/profile/index'

/** 一次性跳转标志：避免 401 导致的循环跳登录页（FR-2.2）。 */
let redirecting = false

function normalize(url: string): string {
  const path = url.split('?')[0]
  return path.startsWith('/') ? path : `/${path}`
}

export function getCurrentRoute(): string {
  const pages = getCurrentPages()
  const current = pages.length ? pages[pages.length - 1] : undefined
  const route = (current as unknown as { route?: string } | undefined)?.route
  return route ? `/${route}` : ''
}

export function isLoginPage(url?: string): boolean {
  const target = url ?? getCurrentRoute()
  return normalize(target) === LOGIN_PAGE
}

/** 跳转登录页；已在登录页或正在跳转时不重复触发（FR-2.2）。 */
export function goLogin(): void {
  if (redirecting || isLoginPage()) {
    return
  }
  redirecting = true
  uni.reLaunch({
    url: LOGIN_PAGE,
    complete: () => {
      redirecting = false
    }
  })
}

/** 登录页 onShow 复位跳转标志（避免标志卡死）。 */
export function resetRedirectFlag(): void {
  redirecting = false
}

/**
 * 401 统一处理（请求层使用）：清会话 → 跳登录页。
 * 403 **不**走此分支（登录态仍有效，由页面渲染无权态，FR-2.3）。
 */
export function handleUnauthorized(): void {
  clearSession()
  goLogin()
}

/** 页面级兜底：未登录返回 false（调用方据此不发请求），并触发跳登录页。 */
export function ensureLoggedIn(): boolean {
  if (isLoggedIn()) {
    return true
  }
  goLogin()
  return false
}

/** 注册全局导航拦截器：未登录时改跳登录页并阻断原导航（FR-2.1）。 */
export function registerNavigationGuard(): void {
  const methods: Array<'navigateTo' | 'redirectTo' | 'reLaunch' | 'switchTab'> = [
    'navigateTo',
    'redirectTo',
    'reLaunch',
    'switchTab'
  ]
  methods.forEach((method) => {
    uni.addInterceptor(method, {
      invoke(args: { url?: string }) {
        const url = args?.url ?? ''
        if (isLoggedIn() || isLoginPage(url)) {
          return true
        }
        uni.reLaunch({ url: LOGIN_PAGE })
        return false
      }
    })
  })
}
