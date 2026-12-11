import styles from './Slot.module.css'

type SlotStatus = 'available' | 'selected' | 'booked'

type SlotProps = {
  /** 화면에는 보이지 않고 보조 기술이 읽는 이름. 예: "월요일 첫 번째 칸" */
  label: string
  status: SlotStatus
  onSelect?: () => void
}

const STATUS_TEXT: Record<SlotStatus, string> = {
  available: '예약 가능',
  selected: '선택함',
  booked: '예약됨',
}

export function Slot({ label, status, onSelect }: SlotProps) {
  return (
    <button
      type="button"
      className={`${styles.slot} ${styles[status]}`}
      aria-label={`${label}, ${STATUS_TEXT[status]}`}
      aria-pressed={status === 'booked' ? undefined : status === 'selected'}
      disabled={status === 'booked'}
      onClick={onSelect}
    />
  )
}
