import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { SelectField } from '../../../components/SelectField'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { ID_GUIDE, ID_PATTERN, withoutUppercase } from '../../../lib/idFormat'
import type { SubmitState } from '../../../lib/submitState'
import { DEFAULT_TIMEZONE, TIMEZONES } from '../../../lib/timezones'
import { signUp } from '../api'
import type { InvitationInfo } from '../types'

type SignupFormProps = {
  code: string
  invitation: InvitationInfo
  onSignedUp: () => void
}

/** 가입 입력란. 조직 생성 초대 링크면 조직 ID, 조직명, 시간대를 더 받는다. */
export function SignupForm({ code, invitation, onSignedUp }: SignupFormProps) {
  const [loginId, setLoginId] = useState('')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [tenantId, setTenantId] = useState('')
  const [tenantName, setTenantName] = useState('')
  const [timezone, setTimezone] = useState(DEFAULT_TIMEZONE)
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })
  const createsTenant = invitation.kind === 'TENANT_CREATION'

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      await signUp(code, {
        loginId,
        name,
        email,
        password,
        ...(createsTenant ? { tenantId, tenantName, timezone } : {}),
      })
      onSignedUp()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
      <p className={formStyles.text}>
        {invitation.kind === 'MEMBER'
          ? `${invitation.tenantName}의 일반 사용자로 가입합니다.`
          : '가입하면서 새 조직을 만들고 그 조직의 첫 관리자가 됩니다.'}
      </p>
      <TextField
        label="ID"
        value={loginId}
        onChange={(event) => setLoginId(withoutUppercase(event.target.value))}
        pattern={ID_PATTERN}
        maxLength={20}
        autoComplete="username"
        required
      />
      <p className={formStyles.note}>{ID_GUIDE}</p>
      <TextField
        label="이름"
        value={name}
        onChange={(event) => setName(event.target.value)}
        maxLength={50}
        autoComplete="name"
        required
      />
      <TextField
        label="이메일"
        type="email"
        value={email}
        onChange={(event) => setEmail(event.target.value)}
        maxLength={254}
        autoComplete="email"
        required
      />
      <TextField
        label="비밀번호"
        type="password"
        value={password}
        onChange={(event) => setPassword(event.target.value)}
        maxLength={64}
        autoComplete="new-password"
        required
      />
      <p className={formStyles.note}>
        8~64자이고 영문, 숫자, 특수문자를 모두 포함해야 합니다. ID와 같으면 안 됩니다.
      </p>
      {createsTenant ? (
        <>
          <TextField
            label="조직 ID"
            value={tenantId}
            onChange={(event) => setTenantId(withoutUppercase(event.target.value))}
            pattern={ID_PATTERN}
            maxLength={20}
            required
          />
          <p className={formStyles.note}>
            형식은 ID와 같습니다. 다른 조직과 겹칠 수 없고, 만든 뒤에는 바꿀 수 없습니다.
          </p>
          <TextField
            label="조직명"
            value={tenantName}
            onChange={(event) => setTenantName(event.target.value)}
            maxLength={50}
            required
          />
          <SelectField
            label="시간대"
            value={timezone}
            onChange={(event) => setTimezone(event.target.value)}
          >
            {TIMEZONES.map((option) => (
              <option key={option} value={option}>
                {option}
              </option>
            ))}
          </SelectField>
          <p className={formStyles.note}>
            조직명은 나중에 바꿀 수 있습니다. 시간대는 만든 뒤에는 바꿀 수 없습니다.
          </p>
        </>
      ) : null}
      {submit.status === 'error' ? (
        <ErrorAlert title="가입하지 못했습니다">{submit.message}</ErrorAlert>
      ) : null}
      <Button type="submit" disabled={submit.status === 'submitting'}>
        {submit.status === 'submitting' ? '가입하는 중…' : '가입하기'}
      </Button>
    </form>
  )
}
