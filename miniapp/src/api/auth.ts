import { request } from './request'
import type { LoginResult, UserInfo } from '@/types'

/** 小程序登录（免图形验证码）。`auth: false` 避免旧 token 干扰失败提示。 */
export function login(body: { username: string; password: string }): Promise<LoginResult> {
  return request<LoginResult>({
    url: '/auth/miniapp/login',
    method: 'POST',
    data: body,
    auth: false
  })
}

/** 退出登录（写 Redis 黑名单）；失败由调用方吞掉，不阻塞本地退出。 */
export function logout(): Promise<void> {
  return request<void>({ url: '/auth/logout', method: 'POST' })
}

/** 当前登录用户信息。 */
export function me(): Promise<UserInfo> {
  return request<UserInfo>({ url: '/auth/me' })
}
