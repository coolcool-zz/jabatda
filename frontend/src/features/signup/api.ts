import { apiGet, apiPostEmpty } from '../../lib/apiClient'
import type { InvitationInfo, SignupRequest } from './types'

const invitationPath = (code: string) => `/api/invitations/${encodeURIComponent(code)}`

/** 쓸 수 있는 초대 링크인지 확인한다. 쓸 수 없으면(없음, 만료, 폐기, 사용됨) 404로 거절된다. */
export function fetchInvitation(code: string): Promise<InvitationInfo> {
  return apiGet<InvitationInfo>(invitationPath(code))
}

export function signUp(code: string, request: SignupRequest): Promise<void> {
  return apiPostEmpty(`${invitationPath(code)}/accept`, request)
}
