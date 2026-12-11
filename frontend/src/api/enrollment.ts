import { request } from './request'
import type { EnrollableCourse, Enrollment } from '@/types'

/** 学生可选/已选课程（PG-10；服务端裁决 enrollable 与 reason，前端不自行判定）。 */
export function listAvailableCourses(): Promise<EnrollableCourse[]> {
  return request<EnrollableCourse[]>({ url: '/enrollments/available', method: 'get' })
}

/** 选课（PG-10）。 */
export function enrollCourse(courseId: number): Promise<Enrollment> {
  return request<Enrollment>({ url: '/enrollments', method: 'post', data: { courseId } })
}

/** 退课（PG-10 / PG-11 管理员代退）。 */
export function dropEnrollment(id: number): Promise<void> {
  return request<void>({ url: `/enrollments/${id}`, method: 'delete' })
}
