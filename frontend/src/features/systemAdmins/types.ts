/** 전체 관리자 계정. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다. */
export type SystemAdmin = {
  userId: number
  loginId: string
  name: string
  email: string
  isLocked: boolean
  /** 지금 로그인한 사람 자신인가. */
  isSelf: boolean
  /** 최초의 전체 관리자 계정인가. 삭제할 수 없다. */
  isInitial: boolean
}

export type NewSystemAdmin = {
  loginId: string
  name: string
  email: string
}
