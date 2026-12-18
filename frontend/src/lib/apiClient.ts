/*
 * 백엔드 호출의 공용 창구. 각 기능의 api.ts가 이 함수들을 쓴다.
 *
 * 로그인한 사람임은 접근 토큰(`Authorization` 헤더)으로 알린다. 접근 토큰은 30분이면 만료되므로,
 * 만료되어 거절당하면 갱신 토큰으로 새 접근 토큰을 받아 같은 요청을 한 번 다시 보낸다.
 * 갱신 토큰은 화면의 코드가 읽을 수 없는 쿠키에 있고, 브라우저가 `/api` 요청에 알아서 붙인다.
 */
import { clearAccessToken, getAccessToken, setAccessToken } from './accessToken'

const REFRESH_PATH = '/api/auth/refresh'

/** 백엔드가 요청을 거절했다. `code`로 어떤 거절인지 구분한다. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string

  constructor(status: number, code: string, message: string) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
  }
}

function readText(body: unknown, key: string): string | undefined {
  if (typeof body !== 'object' || body === null) {
    return undefined
  }
  const value: unknown = Object.entries(body).find(([name]) => name === key)?.[1]
  return typeof value === 'string' ? value : undefined
}

async function toApiError(response: Response): Promise<ApiError> {
  const errorBody: unknown = await response.json().catch(() => null)
  return new ApiError(
    response.status,
    readText(errorBody, 'code') ?? 'UNKNOWN',
    readText(errorBody, 'message') ?? '요청을 처리하지 못했습니다.',
  )
}

function request(method: string, path: string, body?: unknown): Promise<Response> {
  const headers = new Headers()
  const token = getAccessToken()
  if (token) {
    headers.set('Authorization', `Bearer ${token}`)
  }
  if (body !== undefined) {
    headers.set('Content-Type', 'application/json')
  }
  return fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })
}

let refreshing: Promise<boolean> | null = null

async function requestNewAccessToken(): Promise<boolean> {
  const response = await fetch(REFRESH_PATH, { method: 'POST' })
  if (!response.ok) {
    clearAccessToken()
    return false
  }
  const accessToken = readText(await response.json(), 'accessToken')
  if (accessToken === undefined) {
    clearAccessToken()
    return false
  }
  setAccessToken(accessToken)
  return true
}

/**
 * 갱신 토큰으로 새 접근 토큰을 받는다. 받았으면 `true`.
 * 갱신 토큰은 한 번 쓰면 바뀌므로, 여러 요청이 동시에 만료를 만나도 갱신은 한 번만 보내고 결과를 함께 쓴다.
 */
export function refreshAccessToken(): Promise<boolean> {
  refreshing ??= requestNewAccessToken().finally(() => {
    refreshing = null
  })
  return refreshing
}

/** 접근 토큰이 만료되어 거절당한 것인가. 로그인과 갱신 요청 자체의 거절은 해당하지 않는다. */
function isExpiredLogin(error: ApiError, path: string): boolean {
  return error.status === 401 && error.code === 'UNAUTHENTICATED' && !path.startsWith('/api/auth/')
}

async function send(method: string, path: string, body?: unknown): Promise<Response> {
  const response = await request(method, path, body)
  if (response.ok) {
    return response
  }
  const error = await toApiError(response)
  if (!isExpiredLogin(error, path) || getAccessToken() === null) {
    throw error
  }
  if (!(await refreshAccessToken())) {
    // 갱신 토큰도 쓸 수 없다. 로그인이 끝난 것이므로 처음 화면으로 보내 로그인하게 한다.
    window.location.assign('/')
    throw error
  }
  const retried = await request(method, path, body)
  if (!retried.ok) {
    throw await toApiError(retried)
  }
  return retried
}

export async function apiGet<T>(path: string): Promise<T> {
  const response = await send('GET', path)
  return response.json()
}

export async function apiPost<T>(path: string, body?: unknown): Promise<T> {
  const response = await send('POST', path, body)
  return response.json()
}

export async function apiPut<T>(path: string, body?: unknown): Promise<T> {
  const response = await send('PUT', path, body)
  return response.json()
}

export async function apiPutEmpty(path: string, body?: unknown): Promise<void> {
  await send('PUT', path, body)
}

/** 돌려받는 내용이 없는 요청. */
export async function apiPostEmpty(path: string, body?: unknown): Promise<void> {
  await send('POST', path, body)
}

export async function apiDelete(path: string): Promise<void> {
  await send('DELETE', path)
}

/** 오류를 화면에 보여 줄 문구로 바꾼다. */
export function errorMessage(error: unknown): string {
  if (error instanceof Error) {
    return error.message
  }
  return '알 수 없는 오류가 발생했습니다.'
}
