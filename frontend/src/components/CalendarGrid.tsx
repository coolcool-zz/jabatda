import type { CalendarEntry } from '../lib/calendarDays'
import { isSameMonth } from '../lib/calendarDays'
import { overlaps } from '../lib/reservationSlots'
import { DAY_MS } from '../lib/zonedTime'
import { CalendarDay } from './CalendarDay'
import styles from './CalendarGrid.module.css'

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

type CalendarGridProps = {
  /** 보여 줄 날짜들(각 날의 0시). 일요일부터 7의 배수 개다. */
  days: number[]
  /** 월 달력이라면 그 달에 속한 아무 날. 주 달력이라면 `null`. */
  month: number | null
  today: number
  /** 달력에 올릴 일정. 시작 시각 순이다. */
  entries: CalendarEntry[]
  /** 한 칸에 보여 줄 일정 수의 상한. 넘으면 나머지는 건수로만 적는다. `null`이면 모두 보여 준다. */
  limit: number | null
  /** 날짜를 눌렀을 때 할 일. 주지 않으면 날짜는 누를 수 없다. */
  onOpenDay?: (day: number) => void
  onOpenEntry: (entryId: number) => void
}

/** 주 달력과 월 달력. 날짜마다 그날의 일정을 쌓아서 보여 준다. */
export function CalendarGrid({
  days,
  month,
  today,
  entries,
  limit,
  onOpenDay,
  onOpenEntry,
}: CalendarGridProps) {
  return (
    <div className={month === null ? `${styles.grid} ${styles.week}` : styles.grid}>
      {WEEKDAYS.map((weekday) => (
        <div key={weekday} className={styles.weekday}>
          {weekday}
        </div>
      ))}
      {days.map((day) => (
        <CalendarDay
          key={day}
          day={day}
          isDimmed={month !== null && !isSameMonth(day, month)}
          isToday={day === today}
          entries={entries.filter((entry) => overlaps(entry, { start: day, end: day + DAY_MS }))}
          limit={limit}
          onOpenDay={onOpenDay}
          onOpenEntry={onOpenEntry}
        />
      ))}
    </div>
  )
}
