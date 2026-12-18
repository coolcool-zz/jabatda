/** 구성원 관리가 쓰는 타입. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다. */
export type MemberRole = 'ADMIN' | 'MEMBER'

export type Member = {
  id: number
  loginId: string
  name: string
  email: string
  role: MemberRole
  tagIds: number[]
  isLocked: boolean
  /** 지금 로그인한 사람 자신인가. */
  isSelf: boolean
}
