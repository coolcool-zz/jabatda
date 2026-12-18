/*
 * 예약 현황이 쓰는 타입. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다.
 * API가 정해지면 그 명세에 맞춰 고친다.
 */
import type { RuleSchedule, TimeRange } from '../../lib/reservationSlots'
import type { Tag } from '../../lib/tags'

export type Resource = RuleSchedule & {
  id: number
  name: string
  description: string
  displayOrder: number
  tagIds: number[]
}

/** 서버가 주는 예약. 시각은 ISO 문자열(실제 시점)이다. */
export type Reservation = {
  id: number
  resourceId: number
  memberId: number
  /** 예약한 사람의 이름. 서버가 주지만 화면에는 보여 주지 않는다. */
  memberName: string
  start: string
  end: string
  memo: string
  /** 지금 로그인한 사람이 이 예약을 취소할 수 있는가. 서버가 판단한다. */
  canCancel: boolean
}

/** 화면에 놓기 좋게 시각을 조직 시간대의 벽시계 시각으로 바꾼 예약. */
export type BoardReservation = Omit<Reservation, 'start' | 'end'> & TimeRange

export type NewReservation = {
  resourceId: number
  start: string
  end: string
  memo: string
}

export type BoardData = {
  resources: Resource[]
  tags: Tag[]
  reservations: BoardReservation[]
}

export type BoardView = 'day' | 'week' | 'month'
