import { request } from './request'
import type {
  OptionItem,
  PageResult,
  Student,
  StudentForm,
  StudentQuery
} from '@/types'

export function pageStudents(params: StudentQuery): Promise<PageResult<Student>> {
  return request<PageResult<Student>>({ url: '/students', method: 'get', params })
}

export function getStudent(id: number): Promise<Student> {
  return request<Student>({ url: `/students/${id}`, method: 'get' })
}

export function createStudent(data: StudentForm): Promise<Student> {
  return request<Student>({ url: '/students', method: 'post', data })
}

export function updateStudent(id: number, data: StudentForm): Promise<Student> {
  return request<Student>({ url: `/students/${id}`, method: 'put', data })
}

export function deleteStudent(id: number): Promise<void> {
  return request<void>({ url: `/students/${id}`, method: 'delete' })
}

export function studentOptions(keyword?: string): Promise<OptionItem[]> {
  return request<OptionItem[]>({ url: '/students/options', method: 'get', params: { keyword } })
}
