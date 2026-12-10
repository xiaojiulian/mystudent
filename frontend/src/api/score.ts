import { request } from './request'
import type { PageResult, Score, ScoreForm, ScoreQuery } from '@/types'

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

export function scoreTerms(): Promise<string[]> {
  return request<string[]>({ url: '/scores/terms', method: 'get' })
}
