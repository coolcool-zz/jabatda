/** 달력에 놓을 날짜 계산과 달력의 날짜 칸에 올리는 항목의 모양. 모든 값은 벽시계 시각이다. */
import { DAY_MS, dayOfWeek } from './zonedTime'

/** 달력의 날짜 칸에 올리는 항목 하나. 예약일 수도 있고 예약할 수 있는 자원일 수도 있다. */
export type CalendarItem = {
  id: number
  /** 칸 안에 적는 한 줄. */
  label: string
  /** 마우스를 올리거나 초점을 두면 보여 줄 상세 정보. 한 원소가 한 줄이다. 없으면 빈 배열. */
  detail: string[]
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
