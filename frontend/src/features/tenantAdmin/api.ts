import { apiDelete, apiPost } from '../../lib/apiClient'
import type { NewTenant } from './types'

/** 조직과 첫 관리자 계정을 만들고, 첫 관리자의 임시 비밀번호를 받는다. */
export async function createTenant(tenant: NewTenant): Promise<string> {
  const result = await apiPost<{ temporaryPassword: string }>('/api/admin/tenants', tenant)
  return result.temporaryPassword
}

export function deleteTenant(tenantId: string): Promise<void> {
  return apiDelete(`/api/admin/tenants/${encodeURIComponent(tenantId)}`)
}
