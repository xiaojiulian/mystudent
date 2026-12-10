import { request } from './request'
import type { ChartItem, DashboardOverview } from '@/types'

export function getOverview(): Promise<DashboardOverview> {
  return request<DashboardOverview>({ url: '/dashboard/overview', method: 'get' })
}

export function getScoreDistribution(): Promise<ChartItem[]> {
  return request<ChartItem[]>({ url: '/dashboard/score-distribution', method: 'get' })
}

export function getClassDistribution(): Promise<ChartItem[]> {
  return request<ChartItem[]>({ url: '/dashboard/class-distribution', method: 'get' })
}

export function getEnrollmentTrend(): Promise<ChartItem[]> {
  return request<ChartItem[]>({ url: '/dashboard/enrollment-trend', method: 'get' })
}

export function getCourseTypeDistribution(): Promise<ChartItem[]> {
  return request<ChartItem[]>({ url: '/dashboard/course-type-distribution', method: 'get' })
}
