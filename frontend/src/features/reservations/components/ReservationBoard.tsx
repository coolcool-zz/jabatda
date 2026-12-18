import { useState } from 'react'
import { Button } from '../../../components/Button'
import { CalendarGrid } from '../../../components/CalendarGrid'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { Panel } from '../../../components/Panel'
import { ReservationDetailDialog } from '../../../components/ReservationDetailDialog'
import { TagFilter } from '../../../components/TagFilter'
import { errorMessage } from '../../../lib/apiClient'
import type { TimeRange } from '../../../lib/reservationSlots'
import type { Tenant } from '../../../lib/session'
import { DAY_MS, todayIn } from '../../../lib/zonedTime'
import { daysInView, shiftAnchor } from '../boardRange'
import { cancelReservation } from '../api'
import { useReservationBoard } from '../hooks/useReservationBoard'
import type { BoardView } from '../types'
import { BoardToolbar } from './BoardToolbar'
import { DayView } from './DayView'
import { ReserveDialog } from './ReserveDialog'
import styles from './ReservationBoard.module.css'

/** 월 보기의 한 칸에 보여 줄 예약 수. 넘는 예약은 그날의 일 보기에서 본다. */
const MONTH_VIEW_LIMIT = 3

type OpenDialog =
  | { kind: 'reserve'; resourceId: number; range: TimeRange }
  | { kind: 'detail'; reservationId: number }
  | null

type ReservationBoardProps = {
  tenant: Tenant
  /** 예약을 할 수 있는 사람인가. 전체 관리자는 볼 수만 있다. */
  canReserve: boolean
}

/** 예약 현황. 일·주·월 단위로 자원의 예약을 보여 주고, 일 보기에서 예약하고 취소한다. */
export function ReservationBoard({ tenant, canReserve }: ReservationBoardProps) {
  const [today, setToday] = useState(() => todayIn(tenant.timezone, Date.now()))
  const [view, setView] = useState<BoardView>('day')
  const [anchor, setAnchor] = useState(today)
  const [selectedTagIds, setSelectedTagIds] = useState<number[]>([])
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const [notice, setNotice] = useState('')

  const days = daysInView(view, anchor)
  const firstDay = days[0] ?? anchor
  const board = useReservationBoard(tenant, {
    start: firstDay,
    end: firstDay + days.length * DAY_MS,
  })

  function handleToday() {
    const now = todayIn(tenant.timezone, Date.now())
    setToday(now)
    setAnchor(now)
    setNotice('')
  }

  function handleOpenDay(day: number) {
    setAnchor(day)
    setView('day')
    setNotice('')
  }

  function handleViewChange(nextView: BoardView) {
    setView(nextView)
    setNotice('')
  }

  function handleShift(direction: -1 | 1) {
    setAnchor(shiftAnchor(view, anchor, direction))
    setNotice('')
  }

  function handleToggleTag(tagId: number) {
    setSelectedTagIds((current) =>
      current.includes(tagId) ? current.filter((id) => id !== tagId) : [...current, tagId],
    )
  }

  function handleChanged(message: string) {
    setDialog(null)
    setNotice(message)
    board.reload()
  }

  function renderContent() {
    if (board.state.status === 'loading') {
      return <p className={styles.message}>불러오는 중…</p>
    }
    if (board.state.status === 'error') {
      return (
        <div className={styles.error}>
          <ErrorAlert title="예약 현황을 불러오지 못했습니다">
            {errorMessage(board.state.error)}
          </ErrorAlert>
          <Button variant="secondary" onClick={board.reload}>
            다시 시도
          </Button>
        </div>
      )
    }
    const { resources, reservations } = board.state.data
    if (resources.length === 0) {
      return <p className={styles.message}>예약할 수 있는 자원이 없습니다.</p>
    }
    const visibleResources =
      selectedTagIds.length === 0
        ? resources
        : resources.filter((resource) =>
            resource.tagIds.some((tagId) => selectedTagIds.includes(tagId)),
          )
    if (visibleResources.length === 0) {
      return <p className={styles.message}>고른 태그가 붙은 자원이 없습니다.</p>
    }
    const visibleReservations = reservations.filter((reservation) =>
      visibleResources.some((resource) => resource.id === reservation.resourceId),
    )
    if (view === 'day') {
      return (
        <DayView
          dayStart={anchor}
          resources={visibleResources}
          reservations={visibleReservations}
          canReserve={canReserve}
          onPick={(resourceId, range) => setDialog({ kind: 'reserve', resourceId, range })}
          onOpenReservation={(reservationId) => setDialog({ kind: 'detail', reservationId })}
        />
      )
    }
    return (
      <CalendarGrid
        days={days}
        month={view === 'month' ? anchor : null}
        today={today}
        entries={visibleReservations.map((reservation) => ({
          id: reservation.id,
          start: reservation.start,
          end: reservation.end,
          title:
            visibleResources.find((resource) => resource.id === reservation.resourceId)?.name ??
            '',
          subtitle: reservation.memberName,
          memo: reservation.memo,
        }))}
        limit={view === 'month' ? MONTH_VIEW_LIMIT : null}
        onOpenDay={handleOpenDay}
        onOpenEntry={(reservationId) => setDialog({ kind: 'detail', reservationId })}
      />
    )
  }

  function renderDialog() {
    if (dialog === null || board.state.status !== 'success') {
      return null
    }
    const { resources, reservations } = board.state.data
    if (dialog.kind === 'reserve') {
      const resource = resources.find((candidate) => candidate.id === dialog.resourceId)
      if (!resource) {
        return null
      }
      return (
        <ReserveDialog
          tenant={tenant}
          resource={resource}
          initialRange={dialog.range}
          reservations={reservations.filter(
            (reservation) => reservation.resourceId === resource.id,
          )}
          onClose={() => setDialog(null)}
          onReserved={() => handleChanged('예약했습니다.')}
        />
      )
    }
    const reservation = reservations.find((candidate) => candidate.id === dialog.reservationId)
    const resource = resources.find((candidate) => candidate.id === reservation?.resourceId)
    if (!reservation || !resource) {
      return null
    }
    return (
      <ReservationDetailDialog
        resourceName={resource.name}
        range={reservation}
        memberName={reservation.memberName}
        memo={reservation.memo}
        canCancel={reservation.canCancel}
        onCancel={async () => {
          await cancelReservation(tenant.id, reservation.id)
          handleChanged('예약을 취소했습니다.')
        }}
        onClose={() => setDialog(null)}
      />
    )
  }

  return (
    <div className={styles.page}>
      <header>
        <h1 className={styles.title}>예약 현황</h1>
        <p className={styles.timezone}>
          {tenant.name} · 모든 시각은 조직의 시간대({tenant.timezone}) 기준입니다.
        </p>
      </header>
      <BoardToolbar
        view={view}
        days={days}
        anchor={anchor}
        onViewChange={handleViewChange}
        onShift={handleShift}
        onToday={handleToday}
      />
      {board.state.status === 'success' && board.state.data.tags.length > 0 ? (
        <TagFilter
          tags={board.state.data.tags}
          selectedTagIds={selectedTagIds}
          onToggle={handleToggleTag}
        />
      ) : null}
      {notice ? (
        <p className={styles.notice} role="status">
          {notice}
        </p>
      ) : null}
      <Panel>
        {/* 다른 기간의 예약을 불러오는 동안에는 표를 그대로 두고 누르지 못하게만 한다. */}
        <div
          className={board.isRefreshing ? `${styles.content} ${styles.refreshing}` : styles.content}
          inert={board.isRefreshing}
          aria-busy={board.isRefreshing}
        >
          {renderContent()}
        </div>
      </Panel>
      {renderDialog()}
    </div>
  )
}
