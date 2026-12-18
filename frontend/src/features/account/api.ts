import { apiPostEmpty } from '../../lib/apiClient'

/** 탈퇴한다. 본인 확인을 위해 비밀번호를 함께 보낸다. */
export function withdraw(password: string): Promise<void> {
  return apiPostEmpty('/api/me/withdrawal', { password })
}
