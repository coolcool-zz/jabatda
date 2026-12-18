import type { CalendarItem } from '../lib/calendarDays'
import { formatDate } from '../lib/zonedTime'
import styles from './CalendarGrid.module.css'

type CalendarDayProps = {
  /** 그날의 0시. */
  day: number
  /** 월 달력에서 그 달에 속하지 않는 날. */
  isDimmed: boolean
  isToday: boolean
  /** 그날 칸에 올릴 항목. 보여 줄 순서대로다. */
  items: CalendarItem[]
  /** 보여 줄 항목 수의 상한. 넘으면 나머지는 개수로만 적는다. `null`이면 모두 보여 준다. */
  limit: number | null
  /** 넘친 항목을 셀 때 붙이는 말. 예: "건", "개" */
  overflowUnit: string
  /** 올릴 항목이 없는 날에 적을 말. 주지 않으면 비워 둔다. */
  emptyLabel?: string
  /** 날짜를 눌렀을 때 할 일. 주지 않으면 날짜는 누를 수 없다. */
  onOpenDay?: (day: number) => void
  /** 항목을 눌렀을 때 할 일. 주지 않으면 항목은 누를 수 없고, 그 자리를 눌러도 날짜를 누른 것이 된다. */
  onOpenItem?: (itemId: number) => void
}

/** 달력의 하루 칸. */
export function CalendarDay({
  day,
  isDimmed,
  isToday,
  items,
  limit,
  overflowUnit,
  emptyLabel,
  onOpenDay,
  onOpenItem,
}: CalendarDayProps) {
  const shown = limit === null ? items : items.slice(0, limit)
  const hiddenCount = items.length - shown.length
  const classNames = [styles.day, isDimmed ? styles.dimmed : '', isToday ? styles.today : '']
  const dayOfMonth = new Date(day).getUTCDate()

  return (
    <div className={classNames.filter(Boolean).join(' ')}>
      {onOpenDay ? (
        <button
          type="button"
          className={`${styles.date} ${styles.dateButton}`}
          aria-label={`${formatDate(day)} 일 보기로 이동${isToday ? ' (오늘)' : ''}`}
          onClick={() => onOpenDay(day)}
        >
          {dayOfMonth}
        </button>
      ) : (
        <span className={styles.date} aria-label={`${formatDate(day)}${isToday ? ' (오늘)' : ''}`}>
          {dayOfMonth}
        </span>
      )}
      {shown.map((item) =>
        onOpenItem ? (
          <button
            key={item.id}
            type="button"
            className={styles.chip}
            onClick={() => onOpenItem(item.id)}
          >
            <span className={styles.chipText}>{item.label}</span>
            {item.detail.length > 0 ? (
              <span className={styles.detail}>{item.detail.join('\n')}</span>
            ) : null}
          </button>
        ) : (
          <span key={item.id} className={styles.label}>
            {item.label}
          </span>
        ),
      )}
      {hiddenCount > 0 ? (
        <span className={styles.more}>
          +{hiddenCount}
          {overflowUnit}
        </span>
      ) : null}
      {items.length === 0 && emptyLabel ? <span className={styles.more}>{emptyLabel}</span> : null}
    </div>
  )
}
