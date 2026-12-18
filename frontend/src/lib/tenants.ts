/** 조직 조회. 전체 관리자가 조직을 고를 때와, 고른 조직의 화면을 열 때 쓴다. */
import { apiGet } from './apiClient'
import type { Tenant } from './session'

export function fetchTenants(): Promise<Tenant[]> {
  return apiGet<Tenant[]>('/api/tenants')
}

export function fetchTenant(tenantId: string): Promise<Tenant> {
  return apiGet<Tenant>(`/api/tenants/${encodeURIComponent(tenantId)}`)
}

/*
 * 조직을 만들거나, 지우거나, 이름을 바꾸면 왼쪽 메뉴의 조직 선택도 새 목록을 보여 줘야 한다.
 * 조직 목록을 바꾼 쪽이 `notifyTenantsChanged`를 부르면, 목록을 보여 주는 쪽(useTenants)이 다시 불러온다.
 */
let version = 0
const listeners = new Set<() => void>()

export function notifyTenantsChanged(): void {
  version += 1
  for (const listener of listeners) {
    listener()
  }
}

export function subscribeTenants(listener: () => void): () => void {
  listeners.add(listener)
  return () => {
    listeners.delete(listener)
  }
}

export function tenantsVersion(): number {
  return version
}
