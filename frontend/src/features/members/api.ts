import { apiDelete, apiGet, apiPost, apiPut } from '../../lib/apiClient'
import type { Member, MemberRole } from './types'

const membersPath = (tenantId: string) => `/api/tenants/${encodeURIComponent(tenantId)}/members`

export function fetchMembers(tenantId: string): Promise<Member[]> {
  return apiGet<Member[]>(membersPath(tenantId))
}

export function changeMemberRole(
  tenantId: string,
  memberId: number,
  role: MemberRole,
): Promise<Member> {
  return apiPut<Member>(`${membersPath(tenantId)}/${memberId}/role`, { role })
}

export function setMemberTags(
  tenantId: string,
  memberId: number,
  tagIds: number[],
): Promise<Member> {
  return apiPut<Member>(`${membersPath(tenantId)}/${memberId}/tags`, { tagIds })
}

/** 비밀번호를 초기화하고 임시 비밀번호를 받는다. 잠긴 계정도 함께 풀린다. */
export async function resetMemberPassword(tenantId: string, memberId: number): Promise<string> {
  const result = await apiPost<{ temporaryPassword: string }>(
    `${membersPath(tenantId)}/${memberId}/password-reset`,
  )
  return result.temporaryPassword
}

export function deleteMember(tenantId: string, memberId: number): Promise<void> {
  return apiDelete(`${membersPath(tenantId)}/${memberId}`)
}
