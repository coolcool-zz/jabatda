/** 초대 링크의 종류. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다. */
export type InvitationInfo =
  | { kind: 'MEMBER'; tenantName: string }
  | { kind: 'TENANT_CREATION' }

export type SignupRequest = {
  loginId: string
  name: string
  password: string
  email: string
  /** 조직 생성 초대 링크일 때만 보낸다. */
  tenantId?: string
  tenantName?: string
  timezone?: string
}
