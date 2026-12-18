import type { CalendarEntry } from '../lib/calendarDays'
import { formatDate, formatRange, formatTime } from '../lib/zonedTime'
import styles from './CalendarGrid.module.css'

type CalendarDayProps = {
  /** 그날의 0시. */
  day: number
  /** 월 달력에서 그 달에 속하지 않는 날. */
  isDimmed: boolean
  isToday: boolean
  /** 그날에 걸친 일정. 시작 시각 순이다. */
  entries: CalendarEntry[]
  /** 보여 줄 일정 수의 상한. 넘으면 나머지는 건수로만 적는다. `null`이면 모두 보여 준다. */
  limit: number | null
  /** 날짜를 눌렀을 때 할 일. 주지 않으면 날짜는 누를 수 없다. */
  onOpenDay?: (day: number) => void
  onOpenEntry: (entryId: number) => void
}

/** 달력의 하루 칸. */
export function CalendarDay({
  day,
  isDimmed,
  isToday,
  entries,
  limit,
  onOpenDay,
  onOpenEntry,
}: CalendarDayProps) {
  const shown = limit === null ? entries : entries.slice(0, limit)
  const hiddenCount = entries.length - shown.length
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
      {shown.map((entry) => (
        <button
          key={entry.id}
          type="button"
          className={styles.chip}
          onClick={() => onOpenEntry(entry.id)}
        >
          <span className={styles.chipText}>
            {entry.start < day ? '이어짐' : formatTime(entry.start)} {entry.title}
          </span>
          <span className={styles.detail}>
            {entry.title}
            <br />
            {formatRange(entry.start, entry.end)}
            {entry.subtitle ? (
              <>
                <br />
                {entry.subtitle}
              </>
            ) : null}
            {entry.memo ? (
              <>
                <br />
                {entry.memo}
              </>
            ) : null}
          </span>
        </button>
      ))}
      {hiddenCount > 0 ? <span className={styles.more}>+{hiddenCount}건</span> : null}
    </div>
  )
}
