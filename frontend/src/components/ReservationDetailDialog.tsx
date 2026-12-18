import { useState } from 'react'
import { errorMessage } from '../lib/apiClient'
import type { TimeRange } from '../lib/reservationSlots'
import type { SubmitState } from '../lib/submitState'
import { formatRange } from '../lib/zonedTime'
import { Button } from './Button'
import { Dialog } from './Dialog'
import { ErrorAlert } from './ErrorAlert'
import styles from './ReservationDetailDialog.module.css'

type ReservationDetailDialogProps = {
  resourceName: string
  /** 예약 시간. 조직 시간대의 벽시계 시각이다. */
  range: TimeRange
  /** 예약한 사람. 자기 예약만 모아 보는 화면처럼 적을 필요가 없으면 주지 않는다. */
  memberName?: string
  memo: string
  /** 지금 보는 사람이 이 예약을 취소할 수 있는가. 서버가 판단한 값이다. */
  canCancel: boolean
  /** 예약을 취소한다. 실패하면 던진다. */
  onCancel: () => Promise<void>
  onClose: () => void
}

/** 예약 내용을 보여 주고, 취소할 수 있는 사람에게는 확인을 거쳐 취소하게 한다. */
export function ReservationDetailDialog({
  resourceName,
  range,
  memberName,
  memo,
  canCancel,
  onCancel,
  onClose,
}: ReservationDetailDialogProps) {
  const [isConfirming, setIsConfirming] = useState(false)
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleCancel() {
    setSubmit({ status: 'submitting' })
    try {
      await onCancel()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title={isConfirming ? '예약 취소 확인' : '예약 내용'} onClose={onClose}>
      <div className={styles.content}>
        <dl className={styles.summary}>
          <dt>자원</dt>
          <dd>{resourceName}</dd>
          <dt>예약 시간</dt>
          <dd>{formatRange(range.start, range.end)}</dd>
          {memberName === undefined ? null : (
            <>
              <dt>예약한 사람</dt>
              <dd>{memberName}</dd>
            </>
          )}
          <dt>메모</dt>
          <dd>{memo || '없음'}</dd>
        </dl>
        {isConfirming ? (
          <p className={styles.question}>
            이 예약을 취소할까요? 취소한 예약은 되돌릴 수 없습니다.
          </p>
        ) : null}
        {submit.status === 'error' ? (
          <ErrorAlert title="취소하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={styles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          {isConfirming ? (
            <Button onClick={() => void handleCancel()} disabled={submit.status === 'submitting'}>
              {submit.status === 'submitting' ? '취소하는 중…' : '예약 취소'}
            </Button>
          ) : null}
          {!isConfirming && canCancel ? (
            <Button onClick={() => setIsConfirming(true)}>예약 취소</Button>
          ) : null}
        </div>
      </div>
    </Dialog>
  )
}
