/*
 * 접근 토큰 보관. 메모리에만 두고 브라우저 저장소에는 넣지 않는다.
 * 화면을 새로 열면 사라지지만, 쿠키에 있는 갱신 토큰으로 다시 받으므로 로그인은 이어진다.
 * 저장소에 두지 않는 이유는 화면에 끼어든 스크립트가 꺼내 갈 수 있는 곳에 토큰을 남기지 않기 위해서다.
 */
let accessToken: string | null = null

export function getAccessToken(): string | null {
  return accessToken
}

export function setAccessToken(token: string): void {
  accessToken = token
}

export function clearAccessToken(): void {
  accessToken = null
}
