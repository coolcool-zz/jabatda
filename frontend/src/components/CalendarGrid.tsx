import type { CalendarItem } from '../lib/calendarDays'
import { isSameMonth } from '../lib/calendarDays'
import { CalendarDay } from './CalendarDay'
import styles from './CalendarGrid.module.css'

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

type CalendarGridProps = {
  /** 보여 줄 날짜들(각 날의 0시). 일요일부터 7의 배수 개다. */
  days: number[]
  /** 월 달력이라면 그 달에 속한 아무 날. 주 달력이라면 `null`. */
  month: number | null
  today: number
  /** 그날(0시) 칸에 올릴 항목을 보여 줄 순서대로 돌려준다. */
  itemsOn: (day: number) => CalendarItem[]
  /** 한 칸에 보여 줄 항목 수의 상한. 넘으면 나머지는 개수로만 적는다. `null`이면 모두 보여 준다. */
  limit: number | null
  /** 넘친 항목을 셀 때 붙이는 말. 예: "건", "개" */
  overflowUnit: string
  /** 올릴 항목이 없는 날에 적을 말. 주지 않으면 비워 둔다. */
  emptyLabel?: string
  /** 날짜를 눌렀을 때 할 일. 주지 않으면 날짜는 누를 수 없다. */
  onOpenDay?: (day: number) => void
  /** 항목을 눌렀을 때 할 일. 주지 않으면 항목은 누를 수 없다. */
  onOpenItem?: (itemId: number) => void
}

/** 주 달력과 월 달력. 날짜마다 그날의 항목을 쌓아서 보여 준다. */
export function CalendarGrid({
  days,
  month,
  today,
  itemsOn,
  limit,
  overflowUnit,
  emptyLabel,
  onOpenDay,
  onOpenItem,
}: CalendarGridProps) {
  return (
    <div className={styles.grid}>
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
          items={itemsOn(day)}
          limit={limit}
          overflowUnit={overflowUnit}
          emptyLabel={emptyLabel}
          onOpenDay={onOpenDay}
          onOpenItem={onOpenItem}
        />
      ))}
    </div>
  )
}
