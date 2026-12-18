/** 달력에 놓을 날짜 계산과 달력에 올리는 일정의 모양. 모든 값은 벽시계 시각이다. */
import type { TimeRange } from './reservationSlots'
import { DAY_MS, dayOfWeek } from './zonedTime'

/** 달력의 날짜 칸에 올리는 일정 하나. */
export type CalendarEntry = TimeRange & {
  id: number
  /** 칸 안에 시각과 함께 적는 짧은 이름. */
  title: string
  /** 상세 정보에 덧붙일 한 줄. 예: 예약한 사람. 없으면 빈 문자열. */
  subtitle: string
  memo: string
}

/** `day`가 속한 달에서 `monthOffset`달 떨어진 달의 1일. */
export function firstOfMonth(day: number, monthOffset = 0): number {
  const date = new Date(day)
  return Date.UTC(date.getUTCFullYear(), date.getUTCMonth() + monthOffset, 1)
}

/** `start`부터 하루씩 `count`개의 날짜. */
export function daySequence(start: number, count: number): number[] {
  return Array.from({ length: count }, (_, index) => start + index * DAY_MS)
}

/** 월 달력에 놓을 날짜들. 일요일부터 여섯 주를 채운다. */
export function monthGridDays(anchor: number): number[] {
  const first = firstOfMonth(anchor)
  return daySequence(first - dayOfWeek(first) * DAY_MS, 42)
}

export function isSameMonth(a: number, b: number): boolean {
  return firstOfMonth(a) === firstOfMonth(b)
}
