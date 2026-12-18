import { useState } from 'react'
import type { ReactNode } from 'react'
import { errorMessage } from '../lib/apiClient'
import type { SubmitState } from '../lib/submitState'
import { Button } from './Button'
import { Dialog } from './Dialog'
import { ErrorAlert } from './ErrorAlert'
import styles from './Form.module.css'

type ConfirmDialogProps = {
  title: string
  /** 확인 버튼의 글자. 예: "삭제" */
  confirmLabel: string
  /** 확인을 눌렀을 때 할 일. 실패하면 오류를 대화 상자에 보여 준다. 성공하면 부모가 닫는다. */
  onConfirm: () => Promise<void>
  onClose: () => void
  /** 무엇이 일어나는지 알리는 내용. */
  children: ReactNode
}

/** 되돌릴 수 없는 일을 하기 전에 확인을 받는 대화 상자. */
export function ConfirmDialog({
  title,
  confirmLabel,
  onConfirm,
  onClose,
  children,
}: ConfirmDialogProps) {
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleConfirm() {
    setSubmit({ status: 'submitting' })
    try {
      await onConfirm()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <div className={styles.form}>
        {children}
        {submit.status === 'error' ? (
          <ErrorAlert title="처리하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={styles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button onClick={() => void handleConfirm()} disabled={submit.status === 'submitting'}>
            {submit.status === 'submitting' ? '처리하는 중…' : confirmLabel}
          </Button>
        </div>
      </div>
    </Dialog>
  )
}
