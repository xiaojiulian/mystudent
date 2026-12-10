import { request } from './request'
import type {
  OptionItem,
  PageResult,
  Teacher,
  TeacherForm,
  TeacherQuery
} from '@/types'

export function pageTeachers(params: TeacherQuery): Promise<PageResult<Teacher>> {
  return request<PageResult<Teacher>>({ url: '/teachers', method: 'get', params })
}

export function getTeacher(id: number): Promise<Teacher> {
  return request<Teacher>({ url: `/teachers/${id}`, method: 'get' })
}

export function createTeacher(data: TeacherForm): Promise<Teacher> {
  return request<Teacher>({ url: '/teachers', method: 'post', data })
}

export function updateTeacher(id: number, data: TeacherForm): Promise<Teacher> {
  return request<Teacher>({ url: `/teachers/${id}`, method: 'put', data })
}

export function deleteTeacher(id: number): Promise<void> {
  return request<void>({ url: `/teachers/${id}`, method: 'delete' })
}

export function teacherOptions(): Promise<OptionItem[]> {
  return request<OptionItem[]>({ url: '/teachers/options', method: 'get' })
}
