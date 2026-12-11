import { useState } from 'react'
import { Slot } from '../../../components/Slot'
import styles from './SlotDemo.module.css'

const DAYS = ['월', '화', '수', '목', '금']
const ROWS = [1, 2, 3]
const BOOKED_IDS = ['목-1', '금-2']
const INITIAL_SELECTED_IDS = ['화-1', '월-2', '수-3']

export function SlotDemo() {
  const [selectedIds, setSelectedIds] = useState(INITIAL_SELECTED_IDS)

  function handleSelect(id: string) {
    setSelectedIds((current) =>
      current.includes(id)
        ? current.filter((selectedId) => selectedId !== id)
        : [...current, id],
    )
  }

  return (
    <div>
      <div className={styles.grid}>
        {DAYS.map((day) => (
          <span key={day} className={styles.day}>
            {day}
          </span>
        ))}
        {ROWS.flatMap((row) =>
          DAYS.map((day) => {
            const id = `${day}-${row}`
            const status = BOOKED_IDS.includes(id)
              ? 'booked'
              : selectedIds.includes(id)
                ? 'selected'
                : 'available'
            return (
              <Slot
                key={id}
                label={`${day}요일 ${row}번째 칸`}
                status={status}
                onSelect={() => handleSelect(id)}
              />
            )
          }),
        )}
      </div>
      <p className={styles.caption}>
        빈 칸을 누르면 선택되고, 다시 누르면 풀립니다. 짙은 칸은 이미 예약된
        칸이라 누를 수 없습니다.
      </p>
    </div>
  )
}
