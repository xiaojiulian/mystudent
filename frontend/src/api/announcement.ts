import { request } from './request'
import type {
  Announcement,
  AnnouncementForm,
  AnnouncementQuery,
  PageResult
} from '@/types'

/** 公告列表（PG-21，全校可见 D-4）。 */
export function pageAnnouncements(params: AnnouncementQuery): Promise<PageResult<Announcement>> {
  return request<PageResult<Announcement>>({ url: '/announcements', method: 'get', params })
}

/** 公告详情（PG-22）。 */
export function getAnnouncement(id: number): Promise<Announcement> {
  return request<Announcement>({ url: `/announcements/${id}`, method: 'get' })
}

/** 发布公告（PG-21/PG-22，A/T 全校可见）。 */
export function createAnnouncement(data: AnnouncementForm): Promise<Announcement> {
  return request<Announcement>({ url: '/announcements', method: 'post', data })
}

/** 编辑公告（PG-22，发布者本人或管理员）。 */
export function updateAnnouncement(id: number, data: AnnouncementForm): Promise<Announcement> {
  return request<Announcement>({ url: `/announcements/${id}`, method: 'put', data })
}

/** 撤回公告（PG-22）。 */
export function retractAnnouncement(id: number): Promise<void> {
  return request<void>({ url: `/announcements/${id}/retract`, method: 'post' })
}

/** 标记已读（PG-22，幂等）。 */
export function markAnnouncementRead(id: number): Promise<void> {
  return request<void>({ url: `/announcements/${id}/read`, method: 'post' })
}

/** 已读统计（PG-22，发布者视角）。 */
export function getAnnouncementReads(id: number): Promise<Announcement> {
  return request<Announcement>({ url: `/announcements/${id}/reads`, method: 'get' })
}
