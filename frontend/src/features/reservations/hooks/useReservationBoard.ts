import { useEffect, useState } from 'react'
import type { AsyncState } from '../../../lib/asyncState'
import type { TimeRange } from '../../../lib/reservationSlots'
import type { Tenant } from '../../../lib/session'
import { isoToWallClock, wallClockToIso } from '../../../lib/zonedTime'
import { fetchTags } from '../../../lib/tags'
import { fetchReservations, fetchResources } from '../api'
import type { BoardData } from '../types'

type Loaded = {
  key: string
  state: AsyncState<BoardData>
}

type ReservationBoard = {
  state: AsyncState<BoardData>
  /** 예약하거나 취소한 뒤 다시 불러온다. 다시 불러오는 동안에는 이전 내용을 그대로 보여 준다. */
  reload: () => void
}

/** 한 조직의 자원, 자원 태그, 그리고 `range`(조직 시간대의 벽시계 시각)에 걸친 예약을 불러온다. */
export function useReservationBoard(tenant: Tenant, range: TimeRange): ReservationBoard {
  const [loaded, setLoaded] = useState<Loaded | null>(null)
  const [version, setVersion] = useState(0)
  const { id: tenantId, timezone } = tenant
  const key = `${tenantId}|${range.start}|${range.end}`

  useEffect(() => {
    let isCancelled = false
    const requestKey = `${tenantId}|${range.start}|${range.end}`
    Promise.all([
      fetchResources(tenantId),
      fetchTags(tenantId, 'RESOURCE'),
      fetchReservations(
        tenantId,
        wallClockToIso(range.start, timezone),
        wallClockToIso(range.end, timezone),
      ),
    ]).then(
      ([resources, tags, reservations]) => {
        if (isCancelled) {
          return
        }
        setLoaded({
          key: requestKey,
          state: {
            status: 'success',
            data: {
              resources,
              tags,
              reservations: reservations.map((reservation) => ({
                ...reservation,
                start: isoToWallClock(reservation.start, timezone),
                end: isoToWallClock(reservation.end, timezone),
              })),
            },
          },
        })
      },
      (error: unknown) => {
        if (!isCancelled) {
          setLoaded({ key: requestKey, state: { status: 'error', error } })
        }
      },
    )
    return () => {
      isCancelled = true
    }
  }, [tenantId, timezone, range.start, range.end, version])

  return {
    state: loaded && loaded.key === key ? loaded.state : { status: 'loading' },
    reload: () => setVersion((current) => current + 1),
  }
}
