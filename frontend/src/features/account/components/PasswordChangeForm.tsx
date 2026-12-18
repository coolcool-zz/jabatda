import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { TextField } from '../../../components/TextField'
import { changePassword } from '../../../lib/account'
import { errorMessage } from '../../../lib/apiClient'
import styles from './AccountPage.module.css'

type FormState =
  | { status: 'idle' }
  | { status: 'submitting' }
  | { status: 'done' }
  | { status: 'error'; message: string }

/** 현재 비밀번호와 새 비밀번호를 함께 받아 비밀번호를 바꾼다. */
export function PasswordChangeForm() {
  const [currentPassword, setCurrentPassword] = useState('')
  const [newPassword, setNewPassword] = useState('')
  const [form, setForm] = useState<FormState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setForm({ status: 'submitting' })
    try {
      await changePassword(currentPassword, newPassword)
      setCurrentPassword('')
      setNewPassword('')
      setForm({ status: 'done' })
    } catch (error) {
      setForm({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
      <TextField
        label="현재 비밀번호"
        type="password"
        value={currentPassword}
        onChange={(event) => setCurrentPassword(event.target.value)}
        autoComplete="current-password"
        required
      />
      <TextField
        label="새 비밀번호 (8~64자, 영문·숫자·특수문자 모두 포함)"
        type="password"
        value={newPassword}
        onChange={(event) => setNewPassword(event.target.value)}
        autoComplete="new-password"
        maxLength={64}
        required
      />
      <p className={formStyles.note}>
        바꾸면 다른 기기의 로그인은 끊기고 이 기기는 유지됩니다. 현재 비밀번호를 여러 번 틀리면
        계정이 잠깁니다.
      </p>
      {form.status === 'error' ? (
        <ErrorAlert title="비밀번호를 바꾸지 못했습니다">{form.message}</ErrorAlert>
      ) : null}
      {form.status === 'done' ? (
        <p className={styles.done} role="status">
          비밀번호를 바꿨습니다.
        </p>
      ) : null}
      <div className={formStyles.actions}>
        <Button type="submit" disabled={form.status === 'submitting'}>
          {form.status === 'submitting' ? '바꾸는 중…' : '비밀번호 바꾸기'}
        </Button>
      </div>
    </form>
  )
}
