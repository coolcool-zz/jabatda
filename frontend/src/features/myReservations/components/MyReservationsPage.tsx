import { useState } from 'react'
import { getRouteApi } from '@tanstack/react-router'
import { AsyncContent } from '../../../components/AsyncContent'
import { CalendarGrid } from '../../../components/CalendarGrid'
import { EmptyMessage } from '../../../components/EmptyMessage'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { ReservationDetailDialog } from '../../../components/ReservationDetailDialog'
import { useAsyncData } from '../../../hooks/useAsyncData'
import { firstOfMonth, monthGridDays } from '../../../lib/calendarDays'
import { overlaps } from '../../../lib/reservationSlots'
import { DAY_MS, formatRange, formatTime, isoToWallClock, todayIn } from '../../../lib/zonedTime'
import { cancelMyReservation, fetchMyReservations } from '../api'
import { MonthToolbar } from './MonthToolbar'
import styles from './MyReservationsPage.module.css'

const tenantRoute = getRouteApi('/app/tenants/$tenantId')

/** M-2 내 예약. 자기가 한 예약만 월 달력에 올려 보여 주고, 예약을 누르면 내용을 보고 취소한다. */
export function MyReservationsPage() {
  const { tenant } = tenantRoute.useRouteContext()
  const reservations = useAsyncData(tenant.id, () => fetchMyReservations(tenant.id))
  const [today, setToday] = useState(() => todayIn(tenant.timezone, Date.now()))
  const [month, setMonth] = useState(today)
  const [openedId, setOpenedId] = useState<number | null>(null)
  const [notice, setNotice] = useState('')

  function handleShift(direction: -1 | 1) {
    setMonth(firstOfMonth(month, direction))
    setNotice('')
  }

  function handleToday() {
    const now = todayIn(tenant.timezone, Date.now())
    setToday(now)
    setMonth(now)
    setNotice('')
  }

  async function handleCancel(reservationId: number) {
    await cancelMyReservation(tenant.id, reservationId)
    setOpenedId(null)
    setNotice('예약을 취소했습니다.')
    reservations.reload()
  }

  return (
    <div className={styles.page}>
      <PageHeader
        title="내 예약"
        description={`${tenant.name} · 모든 시각은 조직의 시간대(${tenant.timezone}) 기준입니다.`}
      />
      <MonthToolbar month={month} onShift={handleShift} onToday={handleToday} />
      {notice ? (
        <p className={styles.notice} role="status">
          {notice}
        </p>
      ) : null}
      <Panel>
        <AsyncContent
          state={reservations.state}
          errorTitle="내 예약을 불러오지 못했습니다"
          onRetry={reservations.reload}
        >
          {(list) => {
            const entries = list.map((reservation) => ({
              id: reservation.id,
              start: isoToWallClock(reservation.start, tenant.timezone),
              end: isoToWallClock(reservation.end, tenant.timezone),
              title: reservation.resourceName,
              memo: reservation.memo,
            }))
            const monthRange = { start: firstOfMonth(month), end: firstOfMonth(month, 1) }
            const hasEntryInMonth = entries.some((entry) => overlaps(entry, monthRange))
            const opened = list.find((reservation) => reservation.id === openedId)
            const openedEntry = entries.find((entry) => entry.id === openedId)
            return (
              <div className={styles.calendar}>
                <CalendarGrid
                  days={monthGridDays(month)}
                  month={month}
                  today={today}
                  itemsOn={(day) =>
                    entries
                      .filter((entry) => overlaps(entry, { start: day, end: day + DAY_MS }))
                      .map((entry) => ({
                        id: entry.id,
                        label: `${entry.start < day ? '이어짐' : formatTime(entry.start)} ${entry.title}`,
                        detail: [
                          entry.title,
                          formatRange(entry.start, entry.end),
                          ...(entry.memo ? [entry.memo] : []),
                        ],
                      }))
                  }
                  limit={null}
                  overflowUnit="건"
                  onOpenItem={setOpenedId}
                />
                {/* 달력 아래에 둔다. 위에 두면 예약이 없는 달로 넘길 때마다 달력이 아래로 밀린다. */}
                {hasEntryInMonth ? null : <EmptyMessage>이 달에는 내 예약이 없습니다.</EmptyMessage>}
                {opened && openedEntry ? (
                  <ReservationDetailDialog
                    resourceName={opened.resourceName}
                    range={openedEntry}
                    memo={opened.memo}
                    canCancel={opened.canCancel}
                    onCancel={() => handleCancel(opened.id)}
                    onClose={() => setOpenedId(null)}
                  />
                ) : null}
              </div>
            )
          }}
        </AsyncContent>
      </Panel>
    </div>
  )
}
