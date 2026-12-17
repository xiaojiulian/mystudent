import { request } from './request'
import type {
  DormAssignment,
  DormAssignmentQuery,
  DormBed,
  DormBuilding,
  DormBuildingForm,
  DormBuildingQuery,
  DormInResidenceOption,
  DormRoom,
  DormRoomDetail,
  DormRoomForm,
  DormRoomQuery,
  DormStudentAssign,
  DormStudentHistory,
  DormStudentQuery,
  DormTransfer,
  DormTransferCreateForm,
  DormTransferQuery,
  OptionItem,
  PageResult
} from '@/types'

// ---------------------------------------------------------------- 楼栋

export function pageDormBuildings(params: DormBuildingQuery): Promise<PageResult<DormBuilding>> {
  return request<PageResult<DormBuilding>>({ url: '/dorm/buildings', method: 'get', params })
}

export function dormBuildingOptions(gender?: number): Promise<OptionItem[]> {
  return request<OptionItem[]>({ url: '/dorm/buildings/options', method: 'get', params: { gender } })
}

export function getDormBuilding(id: number): Promise<DormBuilding> {
  return request<DormBuilding>({ url: `/dorm/buildings/${id}`, method: 'get' })
}

export function createDormBuilding(data: DormBuildingForm): Promise<DormBuilding> {
  return request<DormBuilding>({ url: '/dorm/buildings', method: 'post', data })
}

export function updateDormBuilding(id: number, data: DormBuildingForm): Promise<DormBuilding> {
  return request<DormBuilding>({ url: `/dorm/buildings/${id}`, method: 'put', data })
}

export function setDormBuildingStatus(id: number, status: number): Promise<void> {
  return request<void>({ url: `/dorm/buildings/${id}/status`, method: 'put', params: { status } })
}

export function deleteDormBuilding(id: number): Promise<void> {
  return request<void>({ url: `/dorm/buildings/${id}`, method: 'delete' })
}

// ---------------------------------------------------------------- 房间 / 床位

export function pageDormRooms(params: DormRoomQuery): Promise<PageResult<DormRoom>> {
  return request<PageResult<DormRoom>>({ url: '/dorm/rooms', method: 'get', params })
}

export function dormRoomOptions(buildingId: number, onlyAvailable = false): Promise<OptionItem[]> {
  return request<OptionItem[]>({
    url: '/dorm/rooms/options',
    method: 'get',
    params: { buildingId, onlyAvailable }
  })
}

export function getDormRoomDetail(id: number): Promise<DormRoomDetail> {
  return request<DormRoomDetail>({ url: `/dorm/rooms/${id}`, method: 'get' })
}

export function createDormRoom(data: DormRoomForm): Promise<DormRoom> {
  return request<DormRoom>({ url: '/dorm/rooms', method: 'post', data })
}

export function updateDormRoom(id: number, data: DormRoomForm): Promise<DormRoom> {
  return request<DormRoom>({ url: `/dorm/rooms/${id}`, method: 'put', data })
}

export function setDormRoomStatus(id: number, status: number): Promise<void> {
  return request<void>({ url: `/dorm/rooms/${id}/status`, method: 'put', params: { status } })
}

export function deleteDormRoom(id: number): Promise<void> {
  return request<void>({ url: `/dorm/rooms/${id}`, method: 'delete' })
}

export function listDormBeds(roomId: number, onlyFree = false): Promise<DormBed[]> {
  return request<DormBed[]>({
    url: `/dorm/rooms/${roomId}/beds`,
    method: 'get',
    params: { onlyFree }
  })
}

export function createDormBed(data: { roomId: number; bedNo: string }): Promise<DormBed> {
  return request<DormBed>({ url: '/dorm/beds', method: 'post', data })
}

export function updateDormBed(id: number, bedNo: string): Promise<DormBed> {
  return request<DormBed>({ url: `/dorm/beds/${id}`, method: 'put', data: { bedNo } })
}

export function setDormBedStatus(id: number, status: number): Promise<void> {
  return request<void>({ url: `/dorm/beds/${id}/status`, method: 'put', params: { status } })
}

export function deleteDormBed(id: number): Promise<void> {
  return request<void>({ url: `/dorm/beds/${id}`, method: 'delete' })
}

// ---------------------------------------------------------------- 学生 / 分配 / 历史

export function pageAvailableStudents(params: DormStudentQuery): Promise<PageResult<DormStudentAssign>> {
  return request<PageResult<DormStudentAssign>>({
    url: '/dorm/students/available',
    method: 'get',
    params
  })
}

export function listInResidenceStudents(keyword: string): Promise<DormInResidenceOption[]> {
  return request<DormInResidenceOption[]>({
    url: '/dorm/students/in-residence',
    method: 'get',
    params: { keyword }
  })
}

export function pageDormAssignments(params: DormAssignmentQuery): Promise<PageResult<DormAssignment>> {
  return request<PageResult<DormAssignment>>({ url: '/dorm/assignments', method: 'get', params })
}

export function assignDormBed(data: { studentId: number; bedId: number }): Promise<DormAssignment> {
  return request<DormAssignment>({ url: '/dorm/assignments', method: 'post', data })
}

export function checkoutDormAssignment(id: number): Promise<void> {
  return request<void>({ url: `/dorm/assignments/${id}/checkout`, method: 'post' })
}

export function getStudentDormHistory(studentId: number): Promise<DormStudentHistory> {
  return request<DormStudentHistory>({
    url: `/dorm/students/${studentId}/history`,
    method: 'get'
  })
}

// ---------------------------------------------------------------- 调宿

export function pageDormTransfers(params: DormTransferQuery): Promise<PageResult<DormTransfer>> {
  return request<PageResult<DormTransfer>>({ url: '/dorm/transfers', method: 'get', params })
}

export function createDormTransfer(data: DormTransferCreateForm): Promise<DormTransfer> {
  return request<DormTransfer>({ url: '/dorm/transfers', method: 'post', data })
}

export function approveDormTransfer(id: number, remark?: string): Promise<void> {
  return request<void>({ url: `/dorm/transfers/${id}/approve`, method: 'post', data: { remark } })
}

export function rejectDormTransfer(id: number, remark: string): Promise<void> {
  return request<void>({ url: `/dorm/transfers/${id}/reject`, method: 'post', data: { remark } })
}

export function cancelDormTransfer(id: number): Promise<void> {
  return request<void>({ url: `/dorm/transfers/${id}/cancel`, method: 'post' })
}
