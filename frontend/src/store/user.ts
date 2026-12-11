import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import { clearToken, getToken, setToken } from '@/api/request'
import { ROLE, type Role } from '@/config/roles'
import type { LoginPayload, UserInfo } from '@/types'

const USER_KEY = 'sms_user'

/** 只保留非敏感字段落盘（FE-7 / D-7：绝不持久化口令或任何凭据）。 */
function sanitizeUser(user: UserInfo): UserInfo {
  return {
    id: user.id,
    username: user.username,
    realName: user.realName,
    role: user.role,
    refId: user.refId ?? null
  }
}

function loadUser(): UserInfo | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) {
    return null
  }
  try {
    return sanitizeUser(JSON.parse(raw) as UserInfo)
  } catch {
    return null
  }
}

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(getToken())
  const user = ref<UserInfo | null>(loadUser())

  const isLoggedIn = computed(() => Boolean(token.value))
  const role = computed<string>(() => user.value?.role ?? '')
  const refId = computed<number | null>(() => user.value?.refId ?? null)
  const isAdmin = computed(() => role.value === ROLE.ADMIN)
  const isTeacher = computed(() => role.value === ROLE.TEACHER)
  const isStudent = computed(() => role.value === ROLE.STUDENT)
  const displayName = computed(() => user.value?.realName || user.value?.username || '')

  function persistUser(): void {
    if (user.value) {
      localStorage.setItem(USER_KEY, JSON.stringify(sanitizeUser(user.value)))
    } else {
      localStorage.removeItem(USER_KEY)
    }
  }

  /** 是否具备指定角色之一（用于菜单/按钮/路由的体验层判定，最终以服务端为准）。 */
  function hasRole(...roles: Role[]): boolean {
    return Boolean(role.value) && roles.includes(role.value as Role)
  }

  async function login(payload: LoginPayload): Promise<void> {
    const result = await authApi.login(payload)
    token.value = result.token
    user.value = sanitizeUser(result.user)
    setToken(result.token)
    persistUser()
  }

  async function fetchProfile(): Promise<void> {
    const profile = await authApi.getMe()
    user.value = sanitizeUser(profile)
    persistUser()
  }

  async function logout(): Promise<void> {
    try {
      if (token.value) {
        await authApi.logout()
      }
    } finally {
      token.value = ''
      user.value = null
      clearToken()
    }
  }

  return {
    token,
    user,
    role,
    refId,
    isLoggedIn,
    isAdmin,
    isTeacher,
    isStudent,
    displayName,
    hasRole,
    login,
    fetchProfile,
    logout
  }
})
