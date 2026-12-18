import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from '@tanstack/react-router'
import { Button } from '../../../components/Button'
import { CenteredPage } from '../../../components/CenteredPage'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { TextField } from '../../../components/TextField'
import { changePassword } from '../../../lib/account'
import { errorMessage } from '../../../lib/apiClient'
import { forgetSession, logout } from '../../../lib/session'
import type { SubmitState } from '../../../lib/submitState'

/** G-3 새 비밀번호 설정. 임시 비밀번호로 로그인한 사람은 여기서 비밀번호를 정해야 다른 화면을 쓸 수 있다. */
export function NewPasswordPage() {
  const navigate = useNavigate()
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      await changePassword(currentPassword, newPassword)
      forgetSession()
      await navigate({ to: '/' })
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  async function handleLogout() {
    // 서버에 알리지 못해도 이 브라우저에서는 로그아웃한다.
    await logout().catch(() => undefined)
    await navigate({ to: '/login' })
  }

  return (
    <CenteredPage title="새 비밀번호 설정">
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <p className={formStyles.note}>
          임시 비밀번호로 로그인했습니다. 앞으로 쓸 비밀번호를 정해 주세요. 8~64자이고 영문,
          숫자, 특수문자를 모두 포함해야 합니다.
        </p>
        <TextField
          label="현재 비밀번호 (임시 비밀번호)"
          type="password"
          value={currentPassword}
          onChange={(event) => setCurrentPassword(event.target.value)}
          autoComplete="current-password"
          required
        />
        <TextField
          label="새 비밀번호"
          type="password"
          value={newPassword}
          onChange={(event) => setNewPassword(event.target.value)}
          autoComplete="new-password"
          maxLength={64}
          required
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="비밀번호를 바꾸지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={() => void handleLogout()}>
            로그아웃
          </Button>
          <Button type="submit" disabled={submit.status === 'submitting'}>
            {submit.status === 'submitting' ? '저장하는 중…' : '비밀번호 저장'}
          </Button>
        </div>
      </form>
    </CenteredPage>
  )
}
