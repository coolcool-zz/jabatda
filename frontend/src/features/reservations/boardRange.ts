/** 보기 단위(일/주/월)에 따라 화면에 놓을 날짜들을 계산한다. 모든 값은 벽시계 시각의 0시다. */
import { daySequence, firstOfMonth, monthGridDays } from '../../lib/calendarDays'
import { DAY_MS, dayOfWeek } from '../../lib/zonedTime'
import type { BoardView } from './types'

/** 그 보기에서 보여 줄 날짜들. 주는 일요일부터, 월은 여섯 주를 채운다. */
export function daysInView(view: BoardView, anchor: number): number[] {
  if (view === 'day') {
    return [anchor]
  }
  if (view === 'week') {
    return daySequence(anchor - dayOfWeek(anchor) * DAY_MS, 7)
  }
  return monthGridDays(anchor)
}

/** 이전(-1)이나 다음(+1)으로 넘겼을 때의 기준 날짜. */
export function shiftAnchor(view: BoardView, anchor: number, direction: -1 | 1): number {
  if (view === 'day') {
    return anchor + direction * DAY_MS
  }
  if (view === 'week') {
    return anchor + direction * 7 * DAY_MS
  }
  return firstOfMonth(anchor, direction)
}
