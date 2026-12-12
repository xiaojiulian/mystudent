import { getToken } from '@/store/session'
import { handleUnauthorized } from '@/utils/navigate'

const BASE = (import.meta.env.VITE_API_BASE as string | undefined) || 'http://localhost:8080/api'

/** 服务端统一响应结构 `{ code, message, data }`，`code = 0` 表示成功。 */
interface ApiEnvelope<T> {
  code?: number
  message?: string
  data?: T
}

/**
 * 统一业务异常。
 * 服务端存在两套错误通道，此处归一：
 * - 通道 A：业务异常 → HTTP 200 + body.code（如登录失败 401、账号锁定 429、未绑定档案 403）；
 * - 通道 B：鉴权拦截 → HTTP 401 + `{code:401}`。
 */
export class ApiError extends Error {
  /** 服务端 body.code；网络错误为 -1。 */
  readonly code: number
  readonly isNetwork: boolean
  readonly httpStatus: number

  constructor(message: string, code: number, isNetwork: boolean, httpStatus: number) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.isNetwork = isNetwork
    this.httpStatus = httpStatus
  }
}

export interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: Record<string, unknown>
  /** 是否携带 Authorization 头，默认 true；登录接口须传 false。 */
  auth?: boolean
}

/**
 * 唯一与 `uni.request` 交互的地方（NFR-6）：注入 Bearer、双通道判定、401 清会话跳登录。
 * 页面与 api/*.ts 不得直连 `uni.request`。
 */
/** 过滤 undefined 值，避免小程序把 `start=undefined` 拼进查询串。 */
function compact(data?: Record<string, unknown>): Record<string, unknown> | undefined {
  if (!data) {
    return undefined
  }
  const result: Record<string, unknown> = {}
  Object.keys(data).forEach((key) => {
    const value = data[key]
    if (value !== undefined && value !== null && value !== '') {
      result[key] = value
    }
  })
  return result
}

export function request<T>(opts: RequestOptions): Promise<T> {
  return new Promise<T>((resolve, reject) => {
    const token = getToken()
    const withAuth = opts.auth !== false

    uni.request({
      url: `${BASE}${opts.url}`,
      method: opts.method ?? 'GET',
      data: compact(opts.data),
      timeout: 10000,
      header: token && withAuth ? { Authorization: `Bearer ${token}` } : {},
      success: (res) => {
        const body = res.data as ApiEnvelope<T> | undefined

        // 通道 B：鉴权拦截器直接写 HTTP 401
        if (res.statusCode === 401) {
          handleUnauthorized()
          reject(new ApiError(body?.message ?? '登录状态已失效，请重新登录', 401, false, 401))
          return
        }

        // 通道 A：业务异常 → HTTP 200 + body.code
        if (res.statusCode === 200 && body && typeof body.code === 'number') {
          if (body.code === 0) {
            resolve(body.data as T)
            return
          }
          if (body.code === 401) {
            handleUnauthorized()
          }
          // 403 不清会话：登录态仍有效，由页面渲染无权态
          reject(new ApiError(body.message ?? '操作失败，请稍后重试', body.code, false, 200))
          return
        }

        // 其它 HTTP（500 / 404 / 400…）：尽量取 body.message
        reject(
          new ApiError(
            body?.message ?? '服务暂时不可用，请稍后重试',
            typeof body?.code === 'number' ? body.code : res.statusCode,
            false,
            res.statusCode
          )
        )
      },
      fail: () => {
        reject(new ApiError('网络异常，请检查连接后重试', -1, true, 0))
      }
    })
  })
}
