import { request } from './request'
import type { Account, AccountForm, AccountQuery, PageResult } from '@/types'

/** 账号列表（PG-23，仅管理员）。 */
export function pageAccounts(params: AccountQuery): Promise<PageResult<Account>> {
  return request<PageResult<Account>>({ url: '/accounts', method: 'get', params })
}

/** 创建账号（PG-23）。 */
export function createAccount(data: AccountForm): Promise<Account> {
  return request<Account>({ url: '/accounts', method: 'post', data })
}

/** 修改账号（PG-23）。 */
export function updateAccount(id: number, data: AccountForm): Promise<Account> {
  return request<Account>({ url: `/accounts/${id}`, method: 'put', data })
}

/** 启用/停用账号（PG-23）。 */
export function setAccountStatus(id: number, status: number): Promise<void> {
  return request<void>({ url: `/accounts/${id}/status`, method: 'put', params: { status } })
}

/** 重置密码（PG-23）。 */
export function resetAccountPassword(id: number, newPassword: string): Promise<void> {
  return request<void>({
    url: `/accounts/${id}/reset-password`,
    method: 'post',
    params: { newPassword }
  })
}
