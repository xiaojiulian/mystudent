import { request } from './request'
import type {
  Clazz,
  ClazzForm,
  ClazzQuery,
  OptionItem,
  PageResult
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
