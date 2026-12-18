/*
 * 예약 설정으로 시간표의 칸을 계산한다.
 *
 * 화면이 칸을 그리고 고를 수 있는 시각을 내놓는 데 쓴다. 예약을 받을지의 최종 판단은 백엔드가 한다.
 * 규칙은 도메인 설계서의 `ReservationRule`과 같다. 모든 시각은 조직 시간대의 벽시계 시각이다. (zonedTime.ts)
 */
import { DAY_MS, MINUTE_MS, dateKey, startOfDay } from './zonedTime'

/** 예약 설정. 시각은 `09:00` 모양이다. 시작과 끝이 같으면 하루 종일이고, 끝이 시작보다 이르면 다음 날까지다. */
export type ReservationRule = {
  unitMinutes: number
  opensAt: string
  closesAt: string
}

/** 지금의 예약 설정과 바꾸기로 해 둔 예약 설정. `nextRuleFrom`은 `2026-12-16` 모양의 날짜다. */
export type RuleSchedule = {
  rule: ReservationRule
  nextRule: ReservationRule | null
  nextRuleFrom: string | null
}

export type TimeRange = {
  start: number
  end: number
}

const MINUTES_PER_DAY = 1440

function minutesOfDay(time: string): number {
  const [hours = '0', minutes = '0'] = time.split(':')
  return Number(hours) * 60 + Number(minutes)
}

/** 예약 가능 시간의 길이(분). 하루 종일이면 1440. */
export function windowMinutes(rule: ReservationRule): number {
  const difference = minutesOfDay(rule.closesAt) - minutesOfDay(rule.opensAt)
  return difference <= 0 ? difference + MINUTES_PER_DAY : difference
}

/** 그 날짜(벽시계 시각이 속한 날)에 적용되는 예약 설정. */
export function ruleOn(schedule: RuleSchedule, wallMs: number): ReservationRule {
  const { nextRule, nextRuleFrom } = schedule
  if (nextRule && nextRuleFrom && dateKey(wallMs) >= nextRuleFrom) {
    return nextRule
  }
  return schedule.rule
}

/** `start`에서 시작하는 칸이 있으면 그 칸이 끝나는 시각, 없으면 `null`. */
export function slotEndFrom(rule: ReservationRule, start: number): number | null {
  if (start % MINUTE_MS !== 0) {
    return null
  }
  const opensToday = startOfDay(start) + minutesOfDay(rule.opensAt) * MINUTE_MS
  const startsSlot = [opensToday, opensToday - DAY_MS].some((opens) => {
    const offset = (start - opens) / MINUTE_MS
    return (
      offset >= 0 && offset < windowMinutes(rule) && offset % rule.unitMinutes === 0
    )
  })
  return startsSlot ? start + rule.unitMinutes * MINUTE_MS : null
}

/** 시작부터 칸을 이어 가서 끝에 딱 닿는가. 칸마다 그 칸이 시작하는 날의 설정으로 본다. */
export function accepts(schedule: RuleSchedule, range: TimeRange): boolean {
  if (range.start >= range.end) {
    return false
  }
  let cursor = range.start
  while (cursor < range.end) {
    const next = slotEndFrom(ruleOn(schedule, cursor), cursor)
    if (next === null) {
      return false
    }
    cursor = next
  }
  return cursor === range.end
}

/** 그날 시작하는 칸들. 시작 시각 순이다. */
export function slotsOnDay(schedule: RuleSchedule, dayStart: number): TimeRange[] {
  const rule = ruleOn(schedule, dayStart)
  const unit = rule.unitMinutes * MINUTE_MS
  const count = windowMinutes(rule) / rule.unitMinutes
  const opensToday = dayStart + minutesOfDay(rule.opensAt) * MINUTE_MS
  const slots: TimeRange[] = []
  // 예약 가능 시간이 자정을 넘기면 전날에 열린 시간에 속한 칸도 오늘 시작할 수 있다.
  for (const opens of [opensToday - DAY_MS, opensToday]) {
    for (let index = 0; index < count; index += 1) {
      const start = opens + index * unit
      if (start >= dayStart && start < dayStart + DAY_MS) {
        slots.push({ start, end: start + unit })
      }
    }
  }
  return slots.toSorted((a, b) => a.start - b.start)
}

export function overlaps(a: TimeRange, b: TimeRange): boolean {
  return a.start < b.end && b.start < a.end
}

/** 한 시작 시각에서 이어서 예약할 수 있는 끝 시각들. */
export type SlotChain = {
  ends: number[]
  /** 예약 설정이 바뀌는 날에 막혀 더 잇지 못했다. */
  isStoppedByRuleChange: boolean
}

/** `start`부터 빈 칸을 이어 간다. 닫힌 시간이나 이미 예약된 칸을 만나면 멈춘다. */
export function chainFrom(
  schedule: RuleSchedule,
  start: number,
  busy: TimeRange[],
  maxSlots = 96,
): SlotChain {
  const ends: number[] = []
  let cursor = start
  let previousStart = start
  while (ends.length < maxSlots) {
    const end = slotEndFrom(ruleOn(schedule, cursor), cursor)
    if (end === null) {
      const { nextRuleFrom } = schedule
      const isStoppedByRuleChange =
        ends.length > 0 &&
        nextRuleFrom !== null &&
        dateKey(cursor) >= nextRuleFrom &&
        dateKey(previousStart) < nextRuleFrom
      return { ends, isStoppedByRuleChange }
    }
    const slot = { start: cursor, end }
    if (busy.some((range) => overlaps(range, slot))) {
      break
    }
    ends.push(end)
    previousStart = cursor
    cursor = end
  }
  return { ends, isStoppedByRuleChange: false }
}
