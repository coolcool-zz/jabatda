/** 자기 비밀번호 바꾸기. 새 비밀번호 설정 화면과 내 계정 화면이 함께 쓴다. */
import { apiPostEmpty } from './apiClient'

export function changePassword(currentPassword: string, newPassword: string): Promise<void> {
  return apiPostEmpty('/api/me/password', { currentPassword, newPassword })
}
