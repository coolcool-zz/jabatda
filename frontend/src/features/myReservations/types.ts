/** 내가 한 예약. 시각은 ISO 문자열(실제 시점)이다. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다. */
export type MyReservation = {
  id: number
  resourceName: string
  start: string
  end: string
  memo: string
  /** 지금 취소할 수 있는가. 서버가 판단한다. */
  canCancel: boolean
}
