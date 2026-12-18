/*
 * 초대 링크 관리. 구성원 초대 링크(구성원 관리)와 조직 생성 초대 링크(조직 관리)가 함께 쓴다.
 * 둘은 주소만 다르므로 `basePath`로 구분한다.
 */
import { apiDelete, apiGet, apiPost } from './apiClient'

export type InvitationStatus = 'USABLE' | 'USED' | 'EXPIRED' | 'REVOKED'

export type Invitation = {
  code: string
  /** 만료 시점(ISO 문자열). 만료되지 않으면 `null`. */
  expiresAt: string | null
  status: InvitationStatus
}

export const memberInvitationsPath = (tenantId: string) =>
  `/api/tenants/${encodeURIComponent(tenantId)}/invitations`

export const TENANT_INVITATIONS_PATH = '/api/admin/tenant-invitations'

export function fetchInvitations(basePath: string): Promise<Invitation[]> {
  return apiGet<Invitation[]>(basePath)
}

/** `expiresInDays`가 `null`이면 만료되지 않는 링크를 만든다. */
export function createInvitation(
  basePath: string,
  expiresInDays: number | null,
): Promise<Invitation> {
  return apiPost<Invitation>(basePath, { expiresInDays })
}

export function revokeInvitation(basePath: string, code: string): Promise<void> {
  return apiDelete(`${basePath}/${encodeURIComponent(code)}`)
}
