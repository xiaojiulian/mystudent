/**
 * 会话存储：token / user / 过期时间。
 * token 仅存本地（uni.setStorageSync），不写入 URL、不打印日志（NFR-1）。
 */
import { ref } from 'vue'
import type { LoginResult, SessionUser } from '@/types'

const TOKEN_KEY = 'miniapp_token'
const USER_KEY = 'miniapp_user'
const EXPIRE_KEY = 'miniapp_expire_at'

const tokenRef = ref('')
const userRef = ref<SessionUser | null>(null)
const expireAtRef = ref(0)

let initialized = false

/** 冷启动时从本地存储恢复会话（App.vue onLaunch 调用一次）。 */
export function initSession(): void {
  if (initialized) {
    return
  }
  initialized = true
  tokenRef.value = String(uni.getStorageSync(TOKEN_KEY) || '')
  const storedUser = uni.getStorageSync(USER_KEY)
  userRef.value = storedUser && typeof storedUser === 'object' ? (storedUser as SessionUser) : null
  const storedExpire = Number(uni.getStorageSync(EXPIRE_KEY))
  expireAtRef.value = Number.isFinite(storedExpire) ? storedExpire : 0
}

export function getToken(): string {
  return tokenRef.value
}

export function getUser(): SessionUser | null {
  return userRef.value
}

/** 有 token 且未过期才视为已登录（过期视为未登录，避免发一次必然 401 的请求）。 */
export function isLoggedIn(): boolean {
  if (!tokenRef.value || !userRef.value) {
    return false
  }
  if (expireAtRef.value > 0 && Date.now() >= expireAtRef.value) {
    return false
  }
  return true
}

export function saveSession(result: LoginResult): void {
  tokenRef.value = result.token || ''
  userRef.value = result.user ?? null
  expireAtRef.value = Date.now() + Math.max(0, Number(result.expiresIn) || 0) * 1000
  uni.setStorageSync(TOKEN_KEY, tokenRef.value)
  uni.setStorageSync(USER_KEY, userRef.value)
  uni.setStorageSync(EXPIRE_KEY, expireAtRef.value)
}

export function clearSession(): void {
  tokenRef.value = ''
  userRef.value = null
  expireAtRef.value = 0
  uni.removeStorageSync(TOKEN_KEY)
  uni.removeStorageSync(USER_KEY)
  uni.removeStorageSync(EXPIRE_KEY)
}

/** 更新本地缓存的用户信息（/auth/me 返回后可选刷新）。 */
export function updateUser(user: SessionUser): void {
  userRef.value = user
  uni.setStorageSync(USER_KEY, user)
}
