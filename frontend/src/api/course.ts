import { request } from './request'
import type {
  Course,
  CourseForm,
  CourseQuery,
  OptionItem,
  PageResult
} from '@/types'

export function pageCourses(params: CourseQuery): Promise<PageResult<Course>> {
  return request<PageResult<Course>>({ url: '/courses', method: 'get', params })
}

export function getCourse(id: number): Promise<Course> {
  return request<Course>({ url: `/courses/${id}`, method: 'get' })
}

export function createCourse(data: CourseForm): Promise<Course> {
  return request<Course>({ url: '/courses', method: 'post', data })
}

export function updateCourse(id: number, data: CourseForm): Promise<Course> {
  return request<Course>({ url: `/courses/${id}`, method: 'put', data })
}

export function deleteCourse(id: number): Promise<void> {
  return request<void>({ url: `/courses/${id}`, method: 'delete' })
}

export function courseOptions(): Promise<OptionItem[]> {
  return request<OptionItem[]>({ url: '/courses/options', method: 'get' })
}
