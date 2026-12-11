import axios, { AxiosError, type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiResult } from '@/types'

const TOKEN_KEY = 'sms_token'
const USER_KEY = 'sms_user'

export function getToken(): string {
  return localStorage.getItem(TOKEN_KEY) ?? ''
}

export function setToken(token: string): void {
  localStorage.setItem(TOKEN_KEY, token)
}

export function clearToken(): void {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}

/** 业务/网络错误统一载体：页面可据 code 决定「弹窗内提示 / 区块错误态 / 403 无权态」。 */
export class ApiError extends Error {
  readonly code: number
  readonly isNetwork: boolean

  constructor(message: string, code = -1, isNetwork = false) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.isNetwork = isNetwork
  }
}

type AuthFailureHandler = (reason: 'expired') => void
let authFailureHandler: AuthFailureHandler | null = null

/**
 * 注册 401 处理（由应用入口注入路由跳转，避免 request 反向依赖 router）。
 * 处理策略（D-12 / FR-LOGIN-06）：清会话 → 跳登录并保留 redirect，不整页刷新、不死循环。
 */
export function registerAuthFailureHandler(handler: AuthFailureHandler): void {
  authFailureHandler = handler
}

function handleUnauthorized(): void {
  clearToken()
  if (authFailureHandler) {
    authFailureHandler('expired')
    return
  }
  // 未注入时的兜底：仅在非登录页跳转，保留原路径。
  if (!window.location.pathname.startsWith('/login')) {
    const redirect = encodeURIComponent(window.location.pathname + window.location.search)
    window.location.href = `/login?redirect=${redirect}`
  }
}

const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

service.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResult<unknown>
    if (body && typeof body.code === 'number') {
      if (body.code === 0) {
        return body.data
      }
      const message = body.message || '请求失败'
      if (body.code === 401) {
        // 既可能是会话过期，也可能是登录失败（后端对「用户名或密码错误」也返回 code=401）。
        // 先按服务端 message 提示（FR-LOGIN-04），再清会话跳登录并保留 redirect（不整页刷新）。
        ElMessage.error(message)
        handleUnauthorized()
        return Promise.reject(new ApiError(message, 401))
      }
      if (body.code === 403) {
        // 越权：交由调用方决定渲染 403 页/无权态，此处不弹全局误导 toast。
        return Promise.reject(new ApiError(message || '无权访问该数据', 403))
      }
      ElMessage.error(message)
      return Promise.reject(new ApiError(message, body.code))
    }
    return response.data
  },
  (error: AxiosError<ApiResult<unknown>>) => {
    const status = error.response?.status
    const bodyMessage = error.response?.data?.message

    if (status === 401) {
      ElMessage.error('登录已过期，请重新登录')
      handleUnauthorized()
      return Promise.reject(new ApiError('登录已过期，请重新登录', 401))
    }

    if (status === 403) {
      return Promise.reject(new ApiError(bodyMessage || '无权访问该数据', 403))
    }

    if (status && status >= 500) {
      const message = '服务暂时不可用，请稍后重试'
      ElMessage.error(message)
      return Promise.reject(new ApiError(message, status))
    }

    if (error.code === 'ECONNABORTED') {
      const message = '请求超时，请重试'
      ElMessage.error(message)
      return Promise.reject(new ApiError(message, -2, true))
    }

    if (!error.response) {
      const message = '网络异常，请检查连接后重试'
      ElMessage.error(message)
      return Promise.reject(new ApiError(message, -3, true))
    }

    const message = bodyMessage || '请求失败，请稍后重试'
    ElMessage.error(message)
    return Promise.reject(new ApiError(message, status ?? -1))
  }
)

export function request<T>(config: AxiosRequestConfig): Promise<T> {
  return service.request(config) as Promise<T>
}

export default service
