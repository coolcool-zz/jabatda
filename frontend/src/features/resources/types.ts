/** 자원 관리가 쓰는 타입. 응답 모양은 API 목록 문서(docs/2026-12-17-api-list.html)를 따른다. */
import type { ReservationRule, RuleSchedule } from '../../lib/reservationSlots'

/** 관리 화면의 자원. 비활성 자원도 포함한다. */
export type ManagedResource = RuleSchedule & {
  id: number
  name: string
  description: string
  displayOrder: number
  isActive: boolean
  tagIds: number[]
}

export type ResourceInput = {
  name: string
  description: string
  tagIds: number[]
  rule: ReservationRule
}
