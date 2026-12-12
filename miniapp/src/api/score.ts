import { request } from './request'
import type { ScoreReport } from '@/types'

/**
 * 本人成绩与 GPA（明细服务端已按 `examTerm` 降序、`id` 降序，不分页）。
 * 学期筛选项由页面从 `scores` 本地去重派生，不再请求其它接口。
 */
export function myScores(): Promise<ScoreReport> {
  return request<ScoreReport>({ url: '/scores/me' })
}
