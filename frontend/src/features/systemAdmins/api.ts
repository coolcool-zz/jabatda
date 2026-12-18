import { apiDelete, apiGet, apiPost } from '../../lib/apiClient'
import type { NewSystemAdmin, SystemAdmin } from './types'

const ADMINS_PATH = '/api/admin/admins'

export function fetchSystemAdmins(): Promise<SystemAdmin[]> {
  return apiGet<SystemAdmin[]>(ADMINS_PATH)
}

/** 전체 관리자 계정을 만들고 임시 비밀번호를 받는다. */
export async function createSystemAdmin(admin: NewSystemAdmin): Promise<string> {
  const result = await apiPost<{ temporaryPassword: string }>(ADMINS_PATH, admin)
  return result.temporaryPassword
}

/** 다른 전체 관리자의 비밀번호를 초기화하고 임시 비밀번호를 받는다. */
export async function resetSystemAdminPassword(userId: number): Promise<string> {
  const result = await apiPost<{ temporaryPassword: string }>(
    `${ADMINS_PATH}/${userId}/password-reset`,
  )
  return result.temporaryPassword
}

export function deleteSystemAdmin(userId: number): Promise<void> {
  return apiDelete(`${ADMINS_PATH}/${userId}`)
}
