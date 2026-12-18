/*
 * 조직의 시간대로 시각을 다루는 도구.
 *
 * 화면은 브라우저의 시간대가 아니라 조직의 시간대로 시각을 보여 준다.
 * 그래서 "벽시계 시각"을 따로 둔다. 벽시계 시각은 조직의 시간대에서 시계에 보이는 연·월·일·시·분을
 * UTC인 것처럼 밀리초로 적은 숫자다. 이렇게 하면 날짜 계산을 시간대 걱정 없이 숫자 덧셈으로 할 수 있다.
 * 서버와 주고받는 값은 실제 시점(ISO 문자열)이므로, 경계에서 [toWallClock]과 [fromWallClock]으로 바꾼다.
 */

export const MINUTE_MS = 60_000
export const DAY_MS = 24 * 60 * MINUTE_MS

const formatters = new Map<string, Intl.DateTimeFormat>()

function formatterFor(timezone: string): Intl.DateTimeFormat {
  const cached = formatters.get(timezone)
  if (cached) {
    return cached
  }
  const formatter = new Intl.DateTimeFormat('en-US', {
    timeZone: timezone,
    hourCycle: 'h23',
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    hour: 'numeric',
    minute: 'numeric',
    second: 'numeric',
  })
  formatters.set(timezone, formatter)
  return formatter
}

/** 실제 시점(밀리초)을 그 시간대의 벽시계 시각으로 바꾼다. */
export function toWallClock(instantMs: number, timezone: string): number {
  const parts = new Map(
    formatterFor(timezone)
      .formatToParts(new Date(instantMs))
      .map((part) => [part.type, Number(part.value)]),
  )
  return Date.UTC(
    parts.get('year') ?? 0,
    (parts.get('month') ?? 1) - 1,
    parts.get('day') ?? 1,
    parts.get('hour') ?? 0,
    parts.get('minute') ?? 0,
    parts.get('second') ?? 0,
  )
}

/** 벽시계 시각을 실제 시점(밀리초)으로 바꾼다. */
export function fromWallClock(wallMs: number, timezone: string): number {
  const offsetAt = (instantMs: number) =>
    toWallClock(instantMs, timezone) - instantMs
  const firstGuess = wallMs - offsetAt(wallMs)
  return wallMs - offsetAt(firstGuess)
}

/** ISO 문자열로 온 시점을 벽시계 시각으로 바꾼다. */
export function isoToWallClock(iso: string, timezone: string): number {
  return toWallClock(Date.parse(iso), timezone)
}

/** 벽시계 시각을 서버에 보낼 ISO 문자열로 바꾼다. */
export function wallClockToIso(wallMs: number, timezone: string): string {
  return new Date(fromWallClock(wallMs, timezone)).toISOString()
}

/** 그 벽시계 시각이 속한 날의 0시. */
export function startOfDay(wallMs: number): number {
  return Math.floor(wallMs / DAY_MS) * DAY_MS
}

/** 그 시간대의 오늘 0시(벽시계 시각). */
export function todayIn(timezone: string, nowMs: number): number {
  return startOfDay(toWallClock(nowMs, timezone))
}

/** 벽시계 시각의 날짜를 `2026-12-15` 모양으로 돌려준다. */
export function dateKey(wallMs: number): string {
  return new Date(wallMs).toISOString().slice(0, 10)
}

/** 0(일)~6(토). */
export function dayOfWeek(wallMs: number): number {
  return new Date(wallMs).getUTCDay()
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

/** `12월 15일 (화)` */
export function formatDate(wallMs: number): string {
  const date = new Date(wallMs)
  return `${date.getUTCMonth() + 1}월 ${date.getUTCDate()}일 (${WEEKDAYS[date.getUTCDay()]})`
}

/** `2026년 12월` */
export function formatMonth(wallMs: number): string {
  const date = new Date(wallMs)
  return `${date.getUTCFullYear()}년 ${date.getUTCMonth() + 1}월`
}

/** `09:30` */
export function formatTime(wallMs: number): string {
  return new Date(wallMs).toISOString().slice(11, 16)
}

/** `12월 15일 (화) 09:30` */
export function formatDateTime(wallMs: number): string {
  return `${formatDate(wallMs)} ${formatTime(wallMs)}`
}

/** 시작과 끝을 한 줄로. 같은 날이면 날짜를 한 번만 적는다. */
export function formatRange(startWallMs: number, endWallMs: number): string {
  // 끝이 다음 날 0시인 예약은 같은 날의 24:00으로 읽는 편이 자연스럽다.
  const endsAtMidnightOfSameDay =
    endWallMs === startOfDay(startWallMs) + DAY_MS
  if (endsAtMidnightOfSameDay) {
    return `${formatDate(startWallMs)} ${formatTime(startWallMs)} ~ 24:00`
  }
  if (startOfDay(startWallMs) === startOfDay(endWallMs)) {
    return `${formatDate(startWallMs)} ${formatTime(startWallMs)} ~ ${formatTime(endWallMs)}`
  }
  return `${formatDateTime(startWallMs)} ~ ${formatDateTime(endWallMs)}`
}
