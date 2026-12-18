import { useState } from 'react'
import type { FormEvent } from 'react'
import { useNavigate } from '@tanstack/react-router'
import { Button } from '../../../components/Button'
import { CenteredPage } from '../../../components/CenteredPage'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { startSession } from '../../../lib/session'
import type { SubmitState } from '../../../lib/submitState'
import { login } from '../api'

/** G-1 로그인. */
export function LoginPage() {
  const navigate = useNavigate()
  const [loginId, setLoginId] = useState('')
  const [password, setPassword] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      const result = await login(loginId, password)
      startSession(result.accessToken)
      // 어디로 갈지는 `/`가 정한다. 임시 비밀번호면 새 비밀번호 설정으로, 아니면 역할의 첫 화면으로 간다.
      await navigate({ to: '/' })
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <CenteredPage title="로그인">
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <TextField
          label="아이디"
          value={loginId}
          onChange={(event) => setLoginId(event.target.value)}
          autoComplete="username"
          required
        />
        <TextField
          label="비밀번호"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          autoComplete="current-password"
          required
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="로그인하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <Button type="submit" disabled={submit.status === 'submitting'}>
          {submit.status === 'submitting' ? '로그인하는 중…' : '로그인'}
        </Button>
      </form>
    </CenteredPage>
  )
}
