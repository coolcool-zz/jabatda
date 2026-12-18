import { Button } from '../../../components/Button'
import { formatDate, formatMonth } from '../../../lib/zonedTime'
import type { BoardView } from '../types'
import styles from './BoardToolbar.module.css'

const VIEWS: { view: BoardView; name: string }[] = [
  { view: 'day', name: '일' },
  { view: 'week', name: '주' },
  { view: 'month', name: '월' },
]

function periodLabel(view: BoardView, days: number[], anchor: number): string {
  const year = new Date(anchor).getUTCFullYear()
  if (view === 'day') {
    return `${year}년 ${formatDate(anchor)}`
  }
  if (view === 'month') {
    return formatMonth(anchor)
  }
  const first = days[0] ?? anchor
  const last = days.at(-1) ?? anchor
  return `${formatDate(first)} ~ ${formatDate(last)}`
}

type BoardToolbarProps = {
  view: BoardView
  days: number[]
  anchor: number
  onViewChange: (view: BoardView) => void
  onShift: (direction: -1 | 1) => void
  onToday: () => void
}

/** 보기 단위를 고르고 날짜를 앞뒤로 넘긴다. */
export function BoardToolbar({
  view,
  days,
  anchor,
  onViewChange,
  onShift,
  onToday,
}: BoardToolbarProps) {
  return (
    <div className={styles.toolbar}>
      <div className={styles.views} role="group" aria-label="보기 단위">
        {VIEWS.map((option) => (
          <button
            key={option.view}
            type="button"
            className={styles.view}
            aria-pressed={option.view === view}
            onClick={() => onViewChange(option.view)}
          >
            {option.name}
          </button>
        ))}
      </div>
      <div className={styles.moves}>
        <Button variant="secondary" onClick={() => onShift(-1)} aria-label="이전">
          ‹
        </Button>
        <Button variant="secondary" onClick={onToday}>
          오늘
        </Button>
        <Button variant="secondary" onClick={() => onShift(1)} aria-label="다음">
          ›
        </Button>
      </div>
      <p className={styles.label} aria-live="polite">
        {periodLabel(view, days, anchor)}
      </p>
    </div>
  )
}
