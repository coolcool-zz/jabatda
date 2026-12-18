import { useEffect, useState } from 'react'
import type { AsyncState } from '../../../lib/asyncState'
import type { TimeRange } from '../../../lib/reservationSlots'
import type { Tenant } from '../../../lib/session'
import { isoToWallClock, wallClockToIso } from '../../../lib/zonedTime'
import { fetchTags } from '../../../lib/tags'
import type { Tag } from '../../../lib/tags'
import { fetchReservations, fetchResources } from '../api'
import type { BoardData, BoardReservation, Resource } from '../types'

/** 한 번 불러온 결과. `key`는 무엇을 불러온 것인지 나타낸다. */
type Loaded<T> = {
  key: string
  result: { status: 'success'; data: T } | { status: 'error'; error: unknown }
}

/** 날짜와 상관없는 것. 조직의 자원과 자원 태그. */
type Catalog = {
  resources: Resource[]
  tags: Tag[]
}

type ReservationBoard = {
  state: AsyncState<BoardData>
  /**
   * 보는 기간이 바뀌어 그 기간의 예약을 불러오는 중인가. 이 동안 `state`의 예약은 직전 기간의 것이다.
   * 화면은 표를 지우지 않고 그대로 두되, 누르지 못하게 막아야 한다.
   */
  isRefreshing: boolean
  /** 예약하거나 취소한 뒤 자원, 태그, 예약을 모두 다시 불러온다. 그동안에는 이전 내용을 그대로 보여 준다. */
  reload: () => void
}

/**
 * 한 조직의 자원, 자원 태그, 그리고 `range`(조직 시간대의 벽시계 시각)에 걸친 예약을 불러온다.
 *
 * 자원과 태그는 날짜와 상관없으므로 처음 한 번과 `reload` 때만 불러온다. `range`가 바뀌면 예약만 다시 불러오고,
 * 그동안에는 직전에 불러온 내용을 그대로 돌려준다. 화면이 비었다가 다시 그려지지 않게 하기 위해서다.
 */
export function useReservationBoard(tenant: Tenant, range: TimeRange): ReservationBoard {
  const [catalog, setCatalog] = useState<Loaded<Catalog> | null>(null)
  const [reservations, setReservations] = useState<Loaded<BoardReservation[]> | null>(null)
  const [version, setVersion] = useState(0)
  const { id: tenantId, timezone } = tenant
  const rangeKey = `${tenantId}|${range.start}|${range.end}`

  useEffect(() => {
    let isCancelled = false
    Promise.all([fetchResources(tenantId), fetchTags(tenantId, 'RESOURCE')]).then(
      ([resources, tags]) => {
        if (!isCancelled) {
          setCatalog({ key: tenantId, result: { status: 'success', data: { resources, tags } } })
        }
      },
      (error: unknown) => {
        if (!isCancelled) {
          setCatalog({ key: tenantId, result: { status: 'error', error } })
        }
      },
    )
    return () => {
      isCancelled = true
    }
  }, [tenantId, version])

  useEffect(() => {
    let isCancelled = false
    const requestKey = `${tenantId}|${range.start}|${range.end}`
    fetchReservations(
      tenantId,
      wallClockToIso(range.start, timezone),
      wallClockToIso(range.end, timezone),
    ).then(
      (found) => {
        if (isCancelled) {
          return
        }
        setReservations({
          key: requestKey,
          result: {
            status: 'success',
            data: found.map((reservation) => ({
              ...reservation,
              start: isoToWallClock(reservation.start, timezone),
              end: isoToWallClock(reservation.end, timezone),
            })),
          },
        })
      },
      (error: unknown) => {
        if (!isCancelled) {
          setReservations({ key: requestKey, result: { status: 'error', error } })
        }
      },
    )
    return () => {
      isCancelled = true
    }
  }, [tenantId, timezone, range.start, range.end, version])

  const reload = () => setVersion((current) => current + 1)

  if (!catalog || catalog.key !== tenantId || !reservations) {
    return { state: { status: 'loading' }, isRefreshing: false, reload }
  }
  if (catalog.result.status === 'error') {
    return { state: catalog.result, isRefreshing: false, reload }
  }
  const isRefreshing = reservations.key !== rangeKey
  if (reservations.result.status === 'error') {
    // 직전 기간에서 난 오류는 지금 기간과 상관없으므로, 지금 기간의 응답을 기다린다.
    return {
      state: isRefreshing ? { status: 'loading' } : reservations.result,
      isRefreshing: false,
      reload,
    }
  }
  return {
    state: {
      status: 'success',
      data: { ...catalog.result.data, reservations: reservations.result.data },
    },
    isRefreshing,
    reload,
  }
}
