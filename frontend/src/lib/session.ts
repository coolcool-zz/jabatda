/*
 * 지금 로그인한 사람. 여러 기능과 라우팅이 함께 쓴다.
 * 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)의 API-03을 따른다.
 */
import { ApiError, apiGet, apiPostEmpty, refreshAccessToken } from './apiClient'
import { clearAccessToken, getAccessToken, setAccessToken } from './accessToken'

export type Tenant = {
  id: string
  name: string
  /** `Asia/Seoul` 같은 지역 이름. */
  timezone: string
}

export type Role = 'SYSTEM_ADMIN' | 'ADMIN' | 'MEMBER'

export type Session = {
  userId: number
  loginId: string
  name: string
  email: string
  role: Role
  /** 임시 비밀번호로 로그인했다. 새 비밀번호를 정하기 전에는 다른 화면을 쓸 수 없다. */
  mustChangePassword: boolean
  /** 소속 조직. 전체 관리자는 `null`. */
  tenant: Tenant | null
  /** 조직 안에서의 구성원 번호. 전체 관리자는 `null`. */
  memberId: number | null
}

let cached: Promise<Session | null> | null = null

async function fetchSession(): Promise<Session | null> {
  // 화면을 새로 열면 접근 토큰이 없다. 쿠키의 갱신 토큰으로 받아 보고, 못 받으면 로그인하지 않은 것이다.
  if (!getAccessToken() && !(await refreshAccessToken())) {
    return null
  }
  try {
    return await apiGet<Session>('/api/me')
  } catch (error) {
    // 계정이 삭제되는 등으로 로그인이 끊겼다. 지우고 로그인하지 않은 상태로 본다.
    if (error instanceof ApiError && error.status === 401) {
      clearAccessToken()
      return null
    }
    throw error
  }
}

/** 지금 로그인한 사람. 로그인하지 않았으면 `null`. 한 번 불러온 값을 기억해 둔다. */
export function loadSession(): Promise<Session | null> {
  cached ??= fetchSession()
  return cached
}

/** 기억해 둔 값을 버린다. 로그인, 로그아웃, 비밀번호 변경 뒤에 부른다. */
export function forgetSession(): void {
  cached = null
}

export function startSession(accessToken: string): void {
  setAccessToken(accessToken)
  forgetSession()
}

/** 서버에 알리지 않고 이 브라우저의 로그인만 지운다. 탈퇴처럼 계정이 이미 없어진 뒤에 부른다. */
export function endSession(): void {
  clearAccessToken()
  forgetSession()
}

export async function logout(): Promise<void> {
  try {
    await apiPostEmpty('/api/auth/logout')
  } finally {
    clearAccessToken()
    forgetSession()
  }
}
