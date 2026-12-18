import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import type { SubmitState } from '../../../lib/submitState'
import { withdraw } from '../api'

type WithdrawDialogProps = {
  onClose: () => void
  onWithdrawn: () => void
}

/** 탈퇴 확인. 비밀번호를 한 번 더 받는다. */
export function WithdrawDialog({ onClose, onWithdrawn }: WithdrawDialogProps) {
  const [password, setPassword] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      await withdraw(password)
      onWithdrawn()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title="탈퇴 확인" onClose={onClose}>
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <p className={formStyles.text}>
          탈퇴하면 이 계정으로 다시 로그인할 수 없고, 내가 한 예약이 모두 사라집니다. 되돌릴 수
          없습니다.
        </p>
        <TextField
          label="비밀번호"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          autoComplete="current-password"
          required
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="탈퇴하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button type="submit" variant="danger" disabled={submit.status === 'submitting'}>
            {submit.status === 'submitting' ? '탈퇴하는 중…' : '탈퇴'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
