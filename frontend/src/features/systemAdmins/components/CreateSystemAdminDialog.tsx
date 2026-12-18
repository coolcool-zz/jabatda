import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { ID_GUIDE, ID_PATTERN, withoutUppercase } from '../../../lib/idFormat'
import type { SubmitState } from '../../../lib/submitState'
import { createSystemAdmin } from '../api'

type CreateSystemAdminDialogProps = {
  onClose: () => void
  /** 계정을 만들었다. 표시 이름과 임시 비밀번호를 넘긴다. */
  onCreated: (owner: string, temporaryPassword: string) => void
}

/** 전체 관리자 계정을 새로 만든다. */
export function CreateSystemAdminDialog({ onClose, onCreated }: CreateSystemAdminDialogProps) {
  const [loginId, setLoginId] = useState('')
  const [name, setName] = useState('')
  const [email, setEmail] = useState('')
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      const temporaryPassword = await createSystemAdmin({ loginId, name, email })
      onCreated(`${name}(${loginId})`, temporaryPassword)
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title="전체 관리자 만들기" onClose={onClose}>
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <TextField
          label="ID"
          value={loginId}
          onChange={(event) => setLoginId(withoutUppercase(event.target.value))}
          pattern={ID_PATTERN}
          maxLength={20}
          required
        />
        <p className={formStyles.note}>{ID_GUIDE}</p>
        <TextField
          label="이름"
          value={name}
          onChange={(event) => setName(event.target.value)}
          maxLength={50}
          required
        />
        <TextField
          label="이메일"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          maxLength={254}
          required
        />
        {submit.status === 'error' ? (
          <ErrorAlert title="계정을 만들지 못했습니다">{submit.message}</ErrorAlert>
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
