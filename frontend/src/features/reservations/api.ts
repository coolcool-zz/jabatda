import { apiDelete, apiGet, apiPost } from '../../lib/apiClient'
import type { NewReservation, Reservation, Resource } from './types'

const tenantPath = (tenantId: string) => `/api/tenants/${encodeURIComponent(tenantId)}`

/** 예약할 수 있는(활성) 자원. 표시 순서대로 온다. */
export function fetchResources(tenantId: string): Promise<Resource[]> {
  return apiGet<Resource[]>(`${tenantPath(tenantId)}/resources`)
}

/** `from`과 `to` 사이에 걸친 예약. 둘 다 ISO 문자열이다. */
export function fetchReservations(
  tenantId: string,
  from: string,
  to: string,
): Promise<Reservation[]> {
  const query = new URLSearchParams({ from, to })
  return apiGet<Reservation[]>(`${tenantPath(tenantId)}/reservations?${query.toString()}`)
}

export function createReservation(
  tenantId: string,
  reservation: NewReservation,
): Promise<Reservation> {
  return apiPost<Reservation>(`${tenantPath(tenantId)}/reservations`, reservation)
}

export function cancelReservation(tenantId: string, reservationId: number): Promise<void> {
  return apiDelete(`${tenantPath(tenantId)}/reservations/${reservationId}`)
}
