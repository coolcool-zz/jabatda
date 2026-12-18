import { Button } from '../../../components/Button'
import { formatMonth } from '../../../lib/zonedTime'
import styles from './MonthToolbar.module.css'

type MonthToolbarProps = {
  /** 보고 있는 달에 속한 아무 날. */
  month: number
  onShift: (direction: -1 | 1) => void
  onToday: () => void
}

/** 달력의 달을 앞뒤로 넘긴다. */
export function MonthToolbar({ month, onShift, onToday }: MonthToolbarProps) {
  return (
    <div className={styles.toolbar}>
      <div className={styles.moves}>
        <Button variant="secondary" onClick={() => onShift(-1)} aria-label="이전 달">
          ‹
        </Button>
        <Button variant="secondary" onClick={onToday}>
          오늘
        </Button>
        <Button variant="secondary" onClick={() => onShift(1)} aria-label="다음 달">
          ›
        </Button>
      </div>
      <p className={styles.label} aria-live="polite">
        {formatMonth(month)}
      </p>
    </div>
  )
}
