import { apiPost } from '../../lib/apiClient'
import type { LoginResult } from './types'

export function login(loginId: string, password: string): Promise<LoginResult> {
  return apiPost<LoginResult>('/api/auth/login', { loginId, password })
}
