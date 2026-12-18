import { apiPut } from '../../lib/apiClient'
import type { Tenant } from '../../lib/session'

export function renameTenant(tenantId: string, name: string): Promise<Tenant> {
  return apiPut<Tenant>(`/api/tenants/${encodeURIComponent(tenantId)}`, { name })
}
