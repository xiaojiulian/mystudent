import { request } from './request'
import type { AttendanceRecord, AttendanceStats, PageResult } from '@/types'

export interface AttendanceRangeQuery {
  start?: string
  end?: string
}

/**
 * 本人出勤汇总（D-1 口径）。
 * 服务端按登录账号绑定的学生档案限定范围，**不传** studentId。
 */
export function studentStats(query: AttendanceRangeQuery = {}): Promise<AttendanceStats> {
  return request<AttendanceStats>({
    url: '/attendance/stats/student',
    data: { start: query.start, end: query.end }
  })
}

/** 考勤记录分页；学生被服务端强制限定为本人，**不传** studentId。 */
export function attendancePage(
  query: { page: number; size: number } & AttendanceRangeQuery
): Promise<PageResult<AttendanceRecord>> {
  return request<PageResult<AttendanceRecord>>({
    url: '/attendance',
    data: {
      page: query.page,
      size: query.size,
      start: query.start,
      end: query.end
    }
  })
}
