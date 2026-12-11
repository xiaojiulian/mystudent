import { request } from './request'
import type {
  Attendance,
  AttendanceQuery,
  AttendanceStats,
  AttendanceTakeForm,
  PageResult
} from '@/types'

/** 提交点名（PG-17）。 */
export function takeAttendance(data: AttendanceTakeForm): Promise<number> {
  return request<number>({ url: '/attendance/take', method: 'post', data })
}

/** 考勤记录分页（PG-18 / 我的考勤）。 */
export function pageAttendance(params: AttendanceQuery): Promise<PageResult<Attendance>> {
  return request<PageResult<Attendance>>({ url: '/attendance', method: 'get', params })
}

/** 考勤统计（课程/班级维度，PG-18）。 */
export function attendanceStats(params: {
  courseId?: number
  studentId?: number
  clazzId?: number
  start?: string
  end?: string
}): Promise<AttendanceStats> {
  return request<AttendanceStats>({ url: '/attendance/stats', method: 'get', params })
}

/** 学生本人考勤统计（PG-18 / 我的考勤）。 */
export function studentAttendanceStats(params: {
  studentId?: number
  start?: string
  end?: string
}): Promise<AttendanceStats> {
  return request<AttendanceStats>({ url: '/attendance/stats/student', method: 'get', params })
}

/** 班级考勤汇总（PG-07 / PG-18）。 */
export function classAttendanceStats(params: {
  clazzId: number
  courseId?: number
  start?: string
  end?: string
}): Promise<AttendanceStats> {
  return request<AttendanceStats>({ url: '/attendance/stats/class', method: 'get', params })
}
