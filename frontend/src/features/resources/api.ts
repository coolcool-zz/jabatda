import { apiDelete, apiGet, apiPost, apiPut, apiPutEmpty } from '../../lib/apiClient'
import type { ReservationRule } from '../../lib/reservationSlots'
import type { ManagedResource, ResourceInput } from './types'

const resourcesPath = (tenantId: string) =>
  `/api/tenants/${encodeURIComponent(tenantId)}/resources`

/** 조직의 모든 자원. 비활성 자원도 포함하고 표시 순서대로 온다. */
export function fetchAllResources(tenantId: string): Promise<ManagedResource[]> {
  return apiGet<ManagedResource[]>(`${resourcesPath(tenantId)}?includeInactive=true`)
}

export function createResource(tenantId: string, input: ResourceInput): Promise<ManagedResource> {
  return apiPost<ManagedResource>(resourcesPath(tenantId), input)
}

export function updateResource(
  tenantId: string,
  resourceId: number,
  input: ResourceInput,
): Promise<ManagedResource> {
  return apiPut<ManagedResource>(`${resourcesPath(tenantId)}/${resourceId}`, input)
}

/** 예약 설정을 이렇게 바꾸면 사라질 예약의 수를 서버에 묻는다. */
export async function countLostByRuleChange(
  tenantId: string,
  resourceId: number,
  rule: ReservationRule,
): Promise<number> {
  const result = await apiPost<{ lostReservationCount: number }>(
    `${resourcesPath(tenantId)}/${resourceId}/rule-preview`,
    { rule },
  )
  return result.lostReservationCount
}

/** 이 자원에 잡혀 있는 예약의 수. 비활성으로 바꾸거나 삭제하면 모두 사라진다. */
export async function countReservations(tenantId: string, resourceId: number): Promise<number> {
  const result = await apiGet<{ count: number }>(
    `${resourcesPath(tenantId)}/${resourceId}/reservation-count`,
  )
  return result.count
}

export function setResourceActive(
  tenantId: string,
  resourceId: number,
  isActive: boolean,
): Promise<ManagedResource> {
  return apiPut<ManagedResource>(`${resourcesPath(tenantId)}/${resourceId}/active`, { isActive })
}

export function deleteResource(tenantId: string, resourceId: number): Promise<void> {
  return apiDelete(`${resourcesPath(tenantId)}/${resourceId}`)
}

/** 보여 주는 순서를 바꾼다. 조직의 모든 자원 번호를 새 순서대로 보낸다. */
export function reorderResources(tenantId: string, resourceIds: number[]): Promise<void> {
  return apiPutEmpty(`${resourcesPath(tenantId)}/order`, { resourceIds })
}
