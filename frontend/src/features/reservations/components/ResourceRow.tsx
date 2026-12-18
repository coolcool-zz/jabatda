import { useState } from 'react'
import type { TimeRange } from '../../../lib/reservationSlots'
import { formatRange, formatTime } from '../../../lib/zonedTime'
import type { BoardReservation, Resource } from '../types'
import styles from './DayView.module.css'

function unitLabel(minutes: number): string {
  if (minutes % 1440 === 0) {
    return `${minutes / 1440}일 단위`
  }
  if (minutes % 60 === 0) {
    return `${minutes / 60}시간 단위`
  }
  return `${minutes}분 단위`
}

type ResourceRowProps = {
  resource: Resource
  /** 그날 시작하는 칸. `isFree`가 거짓이면 이미 예약된 칸이다. */
  slots: (TimeRange & { isFree: boolean })[]
  reservations: BoardReservation[]
  /** 가로축이 나타내는 시간 범위. */
  axis: TimeRange
  trackMinWidth: number
  canReserve: boolean
  /** 끌어서 고르는 중인 칸의 범위(칸 순서). */
  selection: { first: number; last: number } | null
  onSlotPress: (index: number) => void
  onSlotEnter: (index: number) => void
  /** 키보드로 칸을 골랐다. */
  onSlotActivate: (index: number) => void
  onOpenReservation: (reservationId: number) => void
}

/** 마우스를 올리거나 초점을 둔 예약과, 그 내용을 띄울 화면 위의 자리. */
type OpenTip = { reservationId: number; left: number; top: number }

/** 일 보기의 자원 한 줄. */
export function ResourceRow({
  resource,
  slots,
  reservations,
  axis,
  trackMinWidth,
  canReserve,
  selection,
  onSlotPress,
  onSlotEnter,
  onSlotActivate,
  onOpenReservation,
}: ResourceRowProps) {
  const span = axis.end - axis.start
  const [tip, setTip] = useState<OpenTip | null>(null)
  const tipReservation = reservations.find((reservation) => reservation.id === tip?.reservationId)

  function showTip(reservationId: number, bar: HTMLElement) {
    const rect = bar.getBoundingClientRect()
    // 막대 바로 아래에 띄운다. 가로로 넘기는 영역에 잘리지 않도록 화면 기준 좌표를 쓴다.
    setTip({ reservationId, left: Math.max(rect.left, 0), top: rect.bottom + 4 })
  }

  function placement(range: TimeRange) {
    const start = Math.max(range.start, axis.start)
    const end = Math.min(range.end, axis.end)
    return {
      left: `${((start - axis.start) / span) * 100}%`,
      width: `${((end - start) / span) * 100}%`,
    }
  }

  return (
    <div className={styles.row}>
      <div className={styles.name}>
        {resource.name}
        <span className={styles.unit}>{unitLabel(resource.rule.unitMinutes)}</span>
      </div>
      <div className={styles.track} style={{ minWidth: trackMinWidth }}>
        {slots.map((slot, index) => {
          if (!slot.isFree) {
            return null
          }
          const isSelected =
            selection !== null && index >= selection.first && index <= selection.last
          const className = isSelected ? `${styles.slot} ${styles.selected}` : styles.slot
          if (!canReserve) {
            return <span key={slot.start} className={className} style={placement(slot)} />
          }
          return (
            <button
              key={slot.start}
              type="button"
              className={className}
              style={placement(slot)}
              aria-label={`${resource.name} ${formatTime(slot.start)}부터 예약하기`}
              onPointerDown={(event) => {
                if (event.button === 0) {
                  // 터치에서는 누른 칸이 포인터를 붙잡아 다른 칸으로 끌 수 없으므로 풀어 준다.
                  event.currentTarget.releasePointerCapture(event.pointerId)
                  onSlotPress(index)
                }
              }}
              onPointerEnter={() => onSlotEnter(index)}
              onClick={(event) => {
                // 마우스와 터치는 포인터 이벤트가 처리한다. 여기서는 키보드로 누른 경우만 받는다.
                if (event.detail === 0) {
                  onSlotActivate(index)
                }
              }}
            />
          )
        })}
        {reservations.map((reservation) => (
          <button
            key={reservation.id}
            type="button"
            className={styles.reservation}
            style={placement(reservation)}
            aria-label={`${resource.name} ${formatRange(reservation.start, reservation.end)} 예약${reservation.memo ? `, 메모: ${reservation.memo}` : ''}`}
            onPointerEnter={(event) => showTip(reservation.id, event.currentTarget)}
            onPointerLeave={() => setTip(null)}
            onFocus={(event) => showTip(reservation.id, event.currentTarget)}
            onBlur={() => setTip(null)}
            onClick={() => onOpenReservation(reservation.id)}
          />
        ))}
        {tip && tipReservation ? (
          <div className={styles.tip} style={{ left: tip.left, top: tip.top }} aria-hidden="true">
            {resource.name}
            <br />
            {formatRange(tipReservation.start, tipReservation.end)}
            {tipReservation.memo ? (
              <>
                <br />
                {tipReservation.memo}
              </>
            ) : null}
          </div>
        ) : null}
      </div>
    </div>
  )
}
