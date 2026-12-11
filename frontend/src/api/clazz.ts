import { request } from './request'
import type {
  Clazz,
  ClazzForm,
  ClazzQuery,
  OptionItem,
  PageResult,
  Student
} from '@/types'

export function pageClasses(params: ClazzQuery): Promise<PageResult<Clazz>> {
  return request<PageResult<Clazz>>({ url: '/classes', method: 'get', params })
}

export function getClass(id: number): Promise<Clazz> {
  return request<Clazz>({ url: `/classes/${id}`, method: 'get' })
}

export function createClass(data: ClazzForm): Promise<Clazz> {
  return request<Clazz>({ url: '/classes', method: 'post', data })
}

export function updateClass(id: number, data: ClazzForm): Promise<Clazz> {
  return request<Clazz>({ url: `/classes/${id}`, method: 'put', data })
}

export function deleteClass(id: number): Promise<void> {
  return request<void>({ url: `/classes/${id}`, method: 'delete' })
}

export function classOptions(): Promise<OptionItem[]> {
  return request<OptionItem[]>({ url: '/classes/options', method: 'get' })
}

/** 班级学生名单（PG-07）。 */
export function listClazzStudents(id: number): Promise<Student[]> {
  return request<Student[]>({ url: `/classes/${id}/students`, method: 'get' })
}

/** 分班/调班：把学生移入本班（PG-07，仅管理员）。 */
export function assignStudentsToClass(id: number, studentIds: number[]): Promise<number> {
  return request<number>({ url: `/classes/${id}/assign`, method: 'post', data: { studentIds } })
}
