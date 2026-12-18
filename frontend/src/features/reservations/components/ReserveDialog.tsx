import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { chainFrom, overlaps, slotsOnDay } from '../../../lib/reservationSlots'
import type { TimeRange } from '../../../lib/reservationSlots'
import type { Tenant } from '../../../lib/session'
import type { SubmitState } from '../../../lib/submitState'
import {
  formatDate,
  formatDateTime,
  formatRange,
  formatTime,
  startOfDay,
  wallClockToIso,
} from '../../../lib/zonedTime'
import { createReservation } from '../api'
import type { BoardReservation, Resource } from '../types'
import styles from './ReservationDialog.module.css'

const MEMO_MAX_LENGTH = 100

type ReserveDialogProps = {
  tenant: Tenant
  resource: Resource
  /** 시간표에서 고른 시간. 대화 상자에서 고칠 수 있다. */
  initialRange: TimeRange
  /** 이 자원의 예약. 고를 수 있는 시각을 좁히는 데 쓴다. */
  reservations: BoardReservation[]
  onClose: () => void
  onReserved: () => void
}

/**
 * 예약하기 대화 상자.
 * 고를 수 있는 시각은 편의를 위해 화면에서 좁혀 보여 줄 뿐이고, 예약을 받을지는 서버가 정한다.
 */
export function ReserveDialog({
  tenant,
  resource,
  initialRange,
  reservations,
  onClose,
  onReserved,
}: ReserveDialogProps) {
  const startId = useId()
  const endId = useId()
  const [start, setStart] = useState(initialRange.start)
  const [end, setEnd] = useState(initialRange.end)
  const [memo, setMemo] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  const day = startOfDay(initialRange.start)
  const startOptions = slotsOnDay(resource, day)
    .filter((slot) => !reservations.some((reservation) => overlaps(reservation, slot)))
    .map((slot) => slot.start)
  const chain = chainFrom(resource, start, reservations)
  // 시작을 바꿔 지금의 끝을 쓸 수 없게 되면 가장 짧은 예약으로 맞춘다.
  const selectedEnd = chain.ends.includes(end) ? end : chain.ends[0]
  const formatEnd = (time: number) =>
    startOfDay(time) === day ? formatTime(time) : formatDateTime(time)

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (selectedEnd === undefined) {
      return
    }
    setSubmit({ status: 'submitting' })
    try {
      await createReservation(tenant.id, {
        resourceId: resource.id,
        start: wallClockToIso(start, tenant.timezone),
        end: wallClockToIso(selectedEnd, tenant.timezone),
        memo: memo.trim(),
      })
      onReserved()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title="예약하기" onClose={onClose}>
      <form className={styles.form} onSubmit={(event) => void handleSubmit(event)}>
        <dl className={styles.summary}>
          <dt>자원</dt>
          <dd>{resource.name}</dd>
          <dt>날짜</dt>
          <dd>{formatDate(day)}</dd>
          {selectedEnd === undefined ? null : (
            <>
              <dt>예약 시간</dt>
              <dd>{formatRange(start, selectedEnd)}</dd>
            </>
          )}
        </dl>
        <div className={styles.times}>
          <div className={styles.field}>
            <label className={styles.label} htmlFor={startId}>
              시작
            </label>
            <select
              id={startId}
              className={styles.select}
              value={start}
              onChange={(event) => setStart(Number(event.target.value))}
            >
              {startOptions.map((option) => (
                <option key={option} value={option}>
                  {formatTime(option)}
                </option>
              ))}
            </select>
          </div>
          <div className={styles.field}>
            <label className={styles.label} htmlFor={endId}>
              끝
            </label>
            <select
              id={endId}
              className={styles.select}
              value={selectedEnd ?? ''}
              onChange={(event) => setEnd(Number(event.target.value))}
            >
              {chain.ends.map((option) => (
                <option key={option} value={option}>
                  {formatEnd(option)}
                </option>
              ))}
            </select>
          </div>
        </div>
        {chain.isStoppedByRuleChange && resource.nextRuleFrom ? (
          <p className={styles.note}>
            {resource.nextRuleFrom}부터 이 자원의 예약 설정이 바뀌어, 그날을 넘겨 이어서 예약할
            수 없습니다.
          </p>
        ) : null}
        <TextField
          label={`메모 (선택, ${MEMO_MAX_LENGTH}자까지)`}
          value={memo}
          onChange={(event) => setMemo(event.target.value)}
          maxLength={MEMO_MAX_LENGTH}
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="예약하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={styles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button
            type="submit"
            disabled={submit.status === 'submitting' || selectedEnd === undefined}
          >
            {submit.status === 'submitting' ? '예약하는 중…' : '예약하기'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
