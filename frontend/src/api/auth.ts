import { request } from './request'
import type { Captcha, LoginPayload, LoginResult, PasswordForm, UserInfo } from '@/types'

export function getCaptcha(): Promise<Captcha> {
  return request<Captcha>({ url: '/auth/captcha', method: 'get' })
}

export function login(payload: LoginPayload): Promise<LoginResult> {
  return request<LoginResult>({ url: '/auth/login', method: 'post', data: payload })
}

export function logout(): Promise<void> {
  return request<void>({ url: '/auth/logout', method: 'post' })
}

export function getMe(): Promise<UserInfo> {
  return request<UserInfo>({ url: '/auth/me', method: 'get' })
}

/** 修改本人密码（PG-24）。 */
export function changePassword(payload: PasswordForm): Promise<void> {
  return request<void>({ url: '/auth/password', method: 'put', data: payload })
}
