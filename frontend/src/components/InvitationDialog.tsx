import { useState } from 'react'
import type { FormEvent } from 'react'
import { useAsyncData } from '../hooks/useAsyncData'
import { errorMessage } from '../lib/apiClient'
import { createInvitation, fetchInvitations, revokeInvitation } from '../lib/invitations'
import type { Invitation, InvitationStatus } from '../lib/invitations'
import { AsyncContent } from './AsyncContent'
import { Button } from './Button'
import { Dialog } from './Dialog'
import { ErrorAlert } from './ErrorAlert'
import { RowAction } from './RowAction'
import { RowActions } from './RowActions'
import { SelectField } from './SelectField'
import formStyles from './Form.module.css'
import styles from './ManagerDialog.module.css'

const STATUS_NAMES: Record<InvitationStatus, string> = {
  USABLE: '쓸 수 있음',
  USED: '사용됨',
  EXPIRED: '만료됨',
  REVOKED: '폐기됨',
}

const EXPIRY_OPTIONS = [
  { value: '1', name: '1일' },
  { value: '7', name: '7일' },
  { value: '30', name: '30일' },
  { value: 'none', name: '만료 없음' },
]

function invitationUrl(code: string): string {
  return `${window.location.origin}/invite/${code}`
}

type InvitationDialogProps = {
  title: string
  /** 이 링크가 어떤 링크인지 알리는 문구. */
  guide: string
  /** 초대 링크 API의 주소. 구성원 초대와 조직 생성 초대가 다르다. */
  basePath: string
  /** 만료 시점을 보여 줄 시간대. 없으면 브라우저의 시간대로 보여 준다. */
  timezone?: string
  onClose: () => void
}

/** 초대 링크를 만들고, 복사하고, 폐기한다. */
export function InvitationDialog({
  title,
  guide,
  basePath,
  timezone,
  onClose,
}: InvitationDialogProps) {
  const invitations = useAsyncData(basePath, () => fetchInvitations(basePath))
  const [expiry, setExpiry] = useState('7')
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState('')
  const [copiedCode, setCopiedCode] = useState('')

  async function run(action: () => Promise<unknown>) {
    setIsBusy(true)
    setError('')
    try {
      await action()
      invitations.reload()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setIsBusy(false)
    }
  }

  function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void run(() => createInvitation(basePath, expiry === 'none' ? null : Number(expiry)))
  }

  async function handleCopy(code: string) {
    try {
      await navigator.clipboard.writeText(invitationUrl(code))
      setCopiedCode(code)
    } catch {
      setError('링크를 복사하지 못했습니다. 링크를 직접 골라 복사해 주세요.')
    }
  }

  function expiryText(invitation: Invitation): string {
    if (invitation.expiresAt === null) {
      return '만료 없음'
    }
    const at = new Date(invitation.expiresAt).toLocaleString('ko-KR', {
      timeZone: timezone,
      dateStyle: 'medium',
      timeStyle: 'short',
    })
    return `${at}에 만료`
  }

  return (
    <Dialog title={title} onClose={onClose}>
      <div className={formStyles.form}>
        <p className={formStyles.note}>{guide}</p>
        <AsyncContent
          state={invitations.state}
          errorTitle="초대 링크를 불러오지 못했습니다"
          onRetry={invitations.reload}
        >
          {(list) =>
            list.length === 0 ? (
              <p className={formStyles.note}>만든 링크가 없습니다.</p>
            ) : (
              <ul className={styles.list}>
                {list.map((invitation) => (
                  <li key={invitation.code} className={styles.item}>
                    <span className={styles.grow}>
                      {invitationUrl(invitation.code)}
                      <span className={styles.meta}>
                        {STATUS_NAMES[invitation.status]} · {expiryText(invitation)}
                      </span>
                    </span>
                    {invitation.status === 'USABLE' ? (
                      <RowActions>
                        <RowAction onClick={() => void handleCopy(invitation.code)}>
                          {copiedCode === invitation.code ? '복사함' : '복사'}
                        </RowAction>
                        <RowAction
                          disabled={isBusy}
                          onClick={() => void run(() => revokeInvitation(basePath, invitation.code))}
                        >
                          폐기
                        </RowAction>
                      </RowActions>
                    ) : null}
                  </li>
                ))}
              </ul>
            )
          }
        </AsyncContent>
        <form className={styles.inline} onSubmit={handleCreate}>
          <SelectField
            label="새 링크의 만료 기간"
            value={expiry}
            onChange={(event) => setExpiry(event.target.value)}
          >
            {EXPIRY_OPTIONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.name}
              </option>
            ))}
          </SelectField>
          <Button type="submit" disabled={isBusy}>
            링크 만들기
          </Button>
        </form>
        {error ? <ErrorAlert title="처리하지 못했습니다">{error}</ErrorAlert> : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
        </div>
      </div>
    </Dialog>
  )
}
