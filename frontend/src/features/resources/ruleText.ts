/** 예약 설정을 사람이 읽는 글로 바꾼다. */
import type { ReservationRule } from '../../lib/reservationSlots'

export const MINUTES_PER_DAY = 1440

export function minutesText(minutes: number): string {
  if (minutes % MINUTES_PER_DAY === 0) {
    return `${minutes / MINUTES_PER_DAY}일`
  }
  if (minutes % 60 === 0) {
    return `${minutes / 60}시간`
  }
  return `${minutes}분`
}

/** `540` → `09:00`. 1440은 `24:00`으로 적는다. */
export function clockText(minutes: number): string {
  const hours = String(Math.floor(minutes / 60)).padStart(2, '0')
  const rest = String(minutes % 60).padStart(2, '0')
  return `${hours}:${rest}`
}

export function clockMinutes(time: string): number {
  const [hours = '0', minutes = '0'] = time.split(':')
  return Number(hours) * 60 + Number(minutes)
}

/** 예: `30분 단위, 09:00~18:00`, `1일 단위, 하루 종일` */
export function ruleText(rule: ReservationRule): string {
  const hours =
    rule.opensAt === rule.closesAt
      ? '하루 종일'
      : `${rule.opensAt}~${rule.closesAt === '00:00' ? '24:00' : rule.closesAt}`
  const overnight = rule.closesAt !== '00:00' && rule.closesAt < rule.opensAt ? ' (다음 날)' : ''
  return `${minutesText(rule.unitMinutes)} 단위, ${hours}${overnight}`
}
