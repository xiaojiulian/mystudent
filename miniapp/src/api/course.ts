import { request } from './request'
import type { MyCourse } from '@/types'

/**
 * 本人已选课程（含上课时间段）。
 * 数据范围仅由服务端按登录账号 `refId` 决定；**不传**任何归属参数。
 * 未选课时服务端返回空数组（非 null）。
 */
export function myCourses(): Promise<MyCourse[]> {
  return request<MyCourse[]>({ url: '/miniapp/courses/mine' })
}
