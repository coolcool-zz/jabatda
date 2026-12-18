import { apiDelete, apiGet } from '../../lib/apiClient'
import type { MyReservation } from './types'

const tenantPath = (tenantId: string) => `/api/tenants/${encodeURIComponent(tenantId)}`

/** 내가 한 예약 전부. 시작 시각 순으로 온다. */
export function fetchMyReservations(tenantId: string): Promise<MyReservation[]> {
  return apiGet<MyReservation[]>(`${tenantPath(tenantId)}/my-reservations`)
}

export function cancelMyReservation(tenantId: string, reservationId: number): Promise<void> {
  return apiDelete(`${tenantPath(tenantId)}/reservations/${reservationId}`)
}
