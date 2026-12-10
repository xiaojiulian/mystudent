import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import * as authApi from '@/api/auth'
import { clearToken, getToken, setToken } from '@/api/request'
import type { LoginPayload, UserInfo } from '@/types'

const USER_KEY = 'sms_user'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(getToken())
  const user = ref<UserInfo | null>(loadUser())

  const isLoggedIn = computed(() => Boolean(token.value))
  const isAdmin = computed(() => user.value?.role === 'ADMIN')
  const displayName = computed(() => user.value?.realName || user.value?.username || '')

  function loadUser(): UserInfo | null {
    const raw = localStorage.getItem(USER_KEY)
    if (!raw) {
      return null
    }
    try {
      return JSON.parse(raw) as UserInfo
    } catch {
      return null
    }
  }

  async function login(payload: LoginPayload): Promise<void> {
    const result = await authApi.login(payload)
    token.value = result.token
    user.value = result.user
    setToken(result.token)
    localStorage.setItem(USER_KEY, JSON.stringify(result.user))
  }

  async function fetchProfile(): Promise<void> {
    const profile = await authApi.getMe()
    user.value = profile
    localStorage.setItem(USER_KEY, JSON.stringify(profile))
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
    isLoggedIn,
    isAdmin,
    displayName,
    login,
    fetchProfile,
    logout
  }
})
