import { del, get, post } from './request'

/** 车辆 */
export interface Vehicle {
  id?: number
  plateNo?: string
  model?: string
  seats?: number
  driverId?: number
  deptId?: number
  currentMileage?: number
  insuranceDue?: string
  inspectionDue?: string
  /** 0 空闲 1 出车 2 维修 3 停用 */
  status?: number
  remark?: string
  insuranceSoon?: boolean
  inspectionSoon?: boolean
}

/** 用车申请 */
export interface VehicleApply {
  id?: number
  applyNo?: string
  applicantId?: number
  applicantName?: string
  deptId?: number
  reason?: string
  destination?: string
  startTime?: string
  endTime?: string
  passengers?: number
  vehicleId?: number
  vehiclePlate?: string
  driverId?: number
  /** 0 待派车 1 已派车 2 出车中 3 已归队 4 已取消 */
  status?: number
  dispatcherId?: number
  dispatchTime?: string
  returnTime?: string
  mileage?: number
  remark?: string
}

export function listVehicles() {
  return get<Vehicle[]>('/oa/vehicles')
}

export function saveVehicle(data: Partial<Vehicle>) {
  return post<number>('/oa/vehicles', data)
}

export function removeVehicle(id: number) {
  return del<void>('/oa/vehicles/' + id)
}

export function pageVehicleApplies(params: Record<string, unknown>) {
  return get<{ total: number; rows: VehicleApply[] }>('/oa/vehicles/applies', params)
}

export function myVehicleApplies() {
  return get<VehicleApply[]>('/oa/vehicles/applies/mine')
}

export function applyVehicle(data: Partial<VehicleApply>) {
  return post<number>('/oa/vehicles/applies', data)
}

export function dispatchVehicle(id: number, vehicleId: number, driverId?: number) {
  return post<void>('/oa/vehicles/applies/' + id + '/dispatch', { vehicleId, driverId })
}

export function departVehicle(id: number) {
  return post<void>('/oa/vehicles/applies/' + id + '/depart')
}

export function returnVehicle(id: number, mileage?: number) {
  return post<void>('/oa/vehicles/applies/' + id + '/return', { mileage })
}

export function cancelVehicleApply(id: number, reason?: string) {
  return post<void>('/oa/vehicles/applies/' + id + '/cancel', { reason })
}

export function vehicleReminders() {
  return get<{ insurance: string[]; inspection: string[] }>('/oa/vehicles/reminders')
}
