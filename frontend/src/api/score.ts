import { request } from './request'
import type {
  ImportResult,
  PageResult,
  Score,
  ScoreForm,
  ScoreLog,
  ScoreQuery,
  ScoreReport,
  ScoreStats
} from '@/types'

export function pageScores(params: ScoreQuery): Promise<PageResult<Score>> {
  return request<PageResult<Score>>({ url: '/scores', method: 'get', params })
}

export function createScore(data: ScoreForm): Promise<Score> {
  return request<Score>({ url: '/scores', method: 'post', data })
}

export function updateScore(id: number, data: ScoreForm): Promise<Score> {
  return request<Score>({ url: `/scores/${id}`, method: 'put', data })
}

export function deleteScore(id: number): Promise<void> {
  return request<void>({ url: `/scores/${id}`, method: 'delete' })
}

export function scoresByStudent(studentId: number): Promise<Score[]> {
  return request<Score[]>({ url: `/scores/student/${studentId}`, method: 'get' })
}

/** 学生本人成绩单与 GPA（PG-15）。 */
export function myScoreReport(): Promise<ScoreReport> {
  return request<ScoreReport>({ url: '/scores/me', method: 'get' })
}

/** 成绩统计（PG-16）。 */
export function scoreStats(params: {
  courseId?: number
  clazzId?: number
  examTerm?: string
}): Promise<ScoreStats> {
  return request<ScoreStats>({ url: '/scores/stats', method: 'get', params })
}

/** 成绩变更留痕（PG-12）。 */
export function scoreLogs(id: number): Promise<ScoreLog[]> {
  return request<ScoreLog[]>({ url: `/scores/${id}/logs`, method: 'get' })
}

export function scoreTerms(): Promise<string[]> {
  return request<string[]>({ url: '/scores/terms', method: 'get' })
}

/** 成绩导入（PG-14，multipart）。 */
export function importScores(file: File): Promise<ImportResult> {
  const data = new FormData()
  data.append('file', file)
  return request<ImportResult>({ url: '/scores/import', method: 'post', data })
}

/** 成绩导入模板下载（PG-14）。 */
export function downloadScoreTemplate(): Promise<Blob> {
  return request<Blob>({ url: '/scores/import/template', method: 'get', responseType: 'blob' })
}
