/*
 * 어느 날에 자원을 예약할 수 있는지를 화면에 보여 주려고 계산한다.
 * 일 보기가 빈 칸을 그리는 것과 같은 기준이다. 예약을 받을지의 최종 판단은 백엔드가 한다.
 */
import { overlaps, slotsOnDay } from '../../lib/reservationSlots'
import type { BoardReservation, Resource } from './types'

/**
 * 그날(0시) 시작하는 칸 가운데 아직 예약되지 않은 칸이 하나라도 있는가.
 * `reservations`에는 그날에 걸친 예약이 모두 들어 있어야 한다.
 */
export function hasFreeSlotOn(
  resource: Resource,
  reservations: BoardReservation[],
  dayStart: number,
): boolean {
  const own = reservations.filter((reservation) => reservation.resourceId === resource.id)
  return slotsOnDay(resource, dayStart).some(
    (slot) => !own.some((reservation) => overlaps(reservation, slot)),
  )
}
