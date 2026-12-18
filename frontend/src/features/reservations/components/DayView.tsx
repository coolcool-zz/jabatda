import { useEffect, useRef, useState } from 'react'
import { overlaps, slotsOnDay } from '../../../lib/reservationSlots'
import type { TimeRange } from '../../../lib/reservationSlots'
import { DAY_MS, MINUTE_MS, formatTime } from '../../../lib/zonedTime'
import type { BoardReservation, Resource } from '../types'
import { ResourceRow } from './ResourceRow'
import styles from './DayView.module.css'

const HOUR_MS = 60 * MINUTE_MS
const HOUR_WIDTH_PX = 64

type Drag = {
  resourceId: number
  /** 누르기 시작한 칸과 지금 가리키는 칸의 순서. */
  from: number
  to: number
}

type DayViewProps = {
  /** 보여 줄 날의 0시(벽시계 시각). */
  dayStart: number
  resources: Resource[]
  reservations: BoardReservation[]
  canReserve: boolean
  /** 빈 칸을 눌렀거나 끌어서 시간을 골랐다. */
  onPick: (resourceId: number, range: TimeRange) => void
  onOpenReservation: (reservationId: number) => void
}

/** 일 보기. 자원마다 한 줄씩, 예약 가능 시간을 예약 단위의 칸으로 나눠 보여 준다. */
export function DayView({
  dayStart,
  resources,
  reservations,
  canReserve,
  onPick,
  onOpenReservation,
}: DayViewProps) {
  const [drag, setDrag] = useState<Drag | null>(null)
  const scrollRef = useRef<HTMLDivElement>(null)
  const hoursRef = useRef<HTMLDivElement>(null)
  const day = { start: dayStart, end: dayStart + DAY_MS }

  const rows = resources.map((resource) => {
    const own = reservations.filter((reservation) => reservation.resourceId === resource.id)
    return {
      resource,
      slots: slotsOnDay(resource, dayStart).map((slot) => ({
        ...slot,
        isFree: !own.some((reservation) => overlaps(reservation, slot)),
      })),
      reservations: own.filter((reservation) => overlaps(reservation, day)),
    }
  })

  // 가로축은 그날 칸이나 예약이 있는 시간만큼만 잡는다.
  const edges = rows.flatMap((row) =>
    [...row.slots, ...row.reservations].flatMap((range) => [
      Math.max(range.start, day.start),
      Math.min(range.end, day.end),
    ]),
  )
  const axis =
    edges.length === 0
      ? { start: dayStart + 9 * HOUR_MS, end: dayStart + 18 * HOUR_MS }
      : {
          start: Math.floor(Math.min(...edges) / HOUR_MS) * HOUR_MS,
          end: Math.ceil(Math.max(...edges) / HOUR_MS) * HOUR_MS,
        }
  const hourCount = (axis.end - axis.start) / HOUR_MS
  const hours = Array.from({ length: hourCount }, (_, index) => axis.start + index * HOUR_MS)
  const trackStyle = { minWidth: hourCount * HOUR_WIDTH_PX }

  // 하루 종일 받는 자원이 있으면 가로축이 0시부터라, 낮에만 여는 자원의 칸이 화면 밖에 놓인다.
  // 그래서 처음에는 0시에 시작하지 않는 자원 가운데 가장 이른 칸이 보이도록 옆으로 넘겨 둔다.
  const daytimeStarts = rows.flatMap((row) => {
    const firstSlot = row.slots[0]
    return firstSlot && firstSlot.start > day.start ? [firstSlot.start] : []
  })
  const focusOffset =
    daytimeStarts.length === 0 ? 0 : (Math.min(...daytimeStarts) - axis.start) / (axis.end - axis.start)

  useEffect(() => {
    const scroll = scrollRef.current
    const track = hoursRef.current
    if (scroll && track) {
      scroll.scrollLeft = focusOffset * track.offsetWidth
    }
  }, [dayStart, focusOffset])

  function pick(resourceId: number, from: number, to: number) {
    const row = rows.find((candidate) => candidate.resource.id === resourceId)
    if (!row) {
      return
    }
    const first = Math.min(from, to)
    const target = Math.max(from, to)
    // 끌어서 고른 범위 가운데, 처음 칸부터 빈 칸이 끊기지 않고 이어지는 데까지만 고른다.
    let last = first
    while (last < target) {
      const current = row.slots[last]
      const next = row.slots[last + 1]
      if (!current || !next || !next.isFree || next.start !== current.end) {
        break
      }
      last += 1
    }
    const firstSlot = row.slots[first]
    const lastSlot = row.slots[last]
    if (firstSlot && lastSlot) {
      onPick(resourceId, { start: firstSlot.start, end: lastSlot.end })
    }
  }

  function handleDragEnd() {
    if (drag) {
      setDrag(null)
      pick(drag.resourceId, drag.from, drag.to)
    }
  }

  return (
    <div>
      <div className={styles.scroll} ref={scrollRef}>
        <div
          className={styles.grid}
          onPointerUp={handleDragEnd}
          onPointerLeave={handleDragEnd}
          onPointerCancel={() => setDrag(null)}
        >
          <div className={styles.row} aria-hidden="true">
            <div className={styles.name} />
            <div className={styles.hours} style={trackStyle} ref={hoursRef}>
              {hours.map((hour) => (
                <span
                  key={hour}
                  className={styles.hour}
                  style={{ left: `${((hour - axis.start) / (axis.end - axis.start)) * 100}%` }}
                >
                  {formatTime(hour)}
                </span>
              ))}
            </div>
          </div>
          {rows.map((row) => (
            <ResourceRow
              key={row.resource.id}
              resource={row.resource}
              slots={row.slots}
              reservations={row.reservations}
              axis={axis}
              trackMinWidth={trackStyle.minWidth}
              canReserve={canReserve}
              selection={
                drag && drag.resourceId === row.resource.id
                  ? { first: Math.min(drag.from, drag.to), last: Math.max(drag.from, drag.to) }
                  : null
              }
              onSlotPress={(index) =>
                setDrag({ resourceId: row.resource.id, from: index, to: index })
              }
              onSlotEnter={(index) => {
                if (drag && drag.resourceId === row.resource.id) {
                  setDrag({ ...drag, to: index })
                }
              }}
              onSlotActivate={(index) => pick(row.resource.id, index, index)}
              onOpenReservation={onOpenReservation}
            />
          ))}
        </div>
      </div>
      <p className={styles.hint}>
        {canReserve
          ? '빈 칸을 누르거나 끌어서 예약할 시간을 고릅니다. 예약에 마우스를 올리면 내용이 보이고, 누르면 예약 내용 창이 열립니다.'
          : '예약에 마우스를 올리면 내용이 보이고, 누르면 예약 내용 창이 열립니다.'}
      </p>
    </div>
  )
}
