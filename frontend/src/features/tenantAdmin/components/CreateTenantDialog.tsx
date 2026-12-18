import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { SelectField } from '../../../components/SelectField'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { ID_GUIDE, ID_PATTERN, withoutUppercase } from '../../../lib/idFormat'
import type { SubmitState } from '../../../lib/submitState'
import { DEFAULT_TIMEZONE, TIMEZONES } from '../../../lib/timezones'
import { createTenant } from '../api'

type CreateTenantDialogProps = {
  onClose: () => void
  /** 조직을 만들었다. 첫 관리자의 표시 이름과 임시 비밀번호를 넘긴다. */
  onCreated: (adminOwner: string, temporaryPassword: string) => void
}

/** 초대 링크 없이 조직을 직접 만든다. 첫 관리자 계정을 반드시 함께 만든다. */
export function CreateTenantDialog({ onClose, onCreated }: CreateTenantDialogProps) {
  const [id, setId] = useState('')
  const [name, setName] = useState('')
  const [timezone, setTimezone] = useState(DEFAULT_TIMEZONE)
  const [adminLoginId, setAdminLoginId] = useState('')
  const [adminName, setAdminName] = useState('')
  const [adminEmail, setAdminEmail] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      const temporaryPassword = await createTenant({
        id,
        name,
        timezone,
        admin: { loginId: adminLoginId, name: adminName, email: adminEmail },
      })
      onCreated(`${adminName}(${adminLoginId})`, temporaryPassword)
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title="조직 직접 만들기" onClose={onClose}>
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <div className={formStyles.columns}>
          <TextField
            label="조직 ID"
            value={id}
            onChange={(event) => setId(withoutUppercase(event.target.value))}
            pattern={ID_PATTERN}
            maxLength={20}
            required
          />
          <TextField
            label="조직명"
            value={name}
            onChange={(event) => setName(event.target.value)}
            maxLength={50}
            required
          />
        </div>
        <p className={formStyles.note}>
          조직 ID: {ID_GUIDE} 다른 조직과 겹칠 수 없고 만든 뒤에는 바꿀 수 없습니다.
        </p>
        <SelectField
          label="시간대 (만든 뒤에는 바꿀 수 없음)"
          value={timezone}
          onChange={(event) => setTimezone(event.target.value)}
        >
          {TIMEZONES.map((option) => (
            <option key={option} value={option}>
              {option}
            </option>
          ))}
        </SelectField>
        <div className={formStyles.columns}>
          <TextField
            label="첫 관리자의 ID"
            value={adminLoginId}
            onChange={(event) => setAdminLoginId(withoutUppercase(event.target.value))}
            pattern={ID_PATTERN}
            maxLength={20}
            required
          />
          <TextField
            label="첫 관리자의 이름"
            value={adminName}
            onChange={(event) => setAdminName(event.target.value)}
            maxLength={50}
            required
          />
        </div>
        <TextField
          label="첫 관리자의 이메일"
          type="email"
          value={adminEmail}
          onChange={(event) => setAdminEmail(event.target.value)}
          maxLength={254}
          required
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="조직을 만들지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button type="submit" disabled={submit.status === 'submitting'}>
            {submit.status === 'submitting' ? '만드는 중…' : '만들기'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
