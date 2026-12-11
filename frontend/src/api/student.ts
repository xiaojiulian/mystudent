import { request } from './request'
import type {
  ImportResult,
  OptionItem,
  PageResult,
  Student,
  StudentForm,
  StudentQuery
} from '@/types'

export function pageStudents(params: StudentQuery): Promise<PageResult<Student>> {
  return request<PageResult<Student>>({ url: '/students', method: 'get', params })
}

/** 学生本人档案（PG-04，D-3：学生不使用管理列表）。 */
export function getMyStudentProfile(): Promise<Student> {
  return request<Student>({ url: '/students/me', method: 'get' })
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

/** 学籍导入（PG-05，multipart）。 */
export function importStudents(file: File): Promise<ImportResult> {
  const data = new FormData()
  data.append('file', file)
  return request<ImportResult>({ url: '/students/import', method: 'post', data })
}

/** 学籍导入模板下载（PG-05）。 */
export function downloadStudentTemplate(): Promise<Blob> {
  return request<Blob>({ url: '/students/import/template', method: 'get', responseType: 'blob' })
}

/** 学生名单导出（PG-03，受当前筛选与数据范围约束）。 */
export function exportStudents(params: { keyword?: string; clazzId?: number; status?: number }): Promise<Blob> {
  return request<Blob>({ url: '/students/export', method: 'get', params, responseType: 'blob' })
}
