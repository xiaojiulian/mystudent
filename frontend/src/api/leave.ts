import { request } from './request'
import type { Leave, LeaveForm, LeaveQuery, PageResult } from '@/types'

/** 学生提交请假（PG-20）。 */
export function submitLeave(data: LeaveForm): Promise<Leave> {
  return request<Leave>({ url: '/leaves', method: 'post', data })
}

/** 学生本人请假列表（PG-20）。 */
export function myLeaves(): Promise<Leave[]> {
  return request<Leave[]>({ url: '/leaves/me', method: 'get' })
}

/** 学生撤销待审批请假（PG-20）。 */
export function cancelLeave(id: number): Promise<void> {
  return request<void>({ url: `/leaves/${id}/cancel`, method: 'post' })
}

/** 请假列表（A/T 审批，PG-19）。 */
export function pageLeaves(params: LeaveQuery): Promise<PageResult<Leave>> {
  return request<PageResult<Leave>>({ url: '/leaves', method: 'get', params })
}

/** 通过请假（PG-19；remark 为可选意见）。 */
export function approveLeave(id: number, remark?: string): Promise<void> {
  return request<void>({ url: `/leaves/${id}/approve`, method: 'post', params: { remark } })
}

/** 驳回请假（PG-19；remark 为必填意见，由页面校验）。 */
export function rejectLeave(id: number, remark: string): Promise<void> {
  return request<void>({ url: `/leaves/${id}/reject`, method: 'post', params: { remark } })
}
