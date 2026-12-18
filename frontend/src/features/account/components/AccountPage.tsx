import { useState } from 'react'
import { getRouteApi, useNavigate } from '@tanstack/react-router'
import { Button } from '../../../components/Button'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { endSession } from '../../../lib/session'
import { PasswordChangeForm } from './PasswordChangeForm'
import { WithdrawDialog } from './WithdrawDialog'
import styles from './AccountPage.module.css'

const appRoute = getRouteApi('/app')

/** M-3 내 계정. 비밀번호 변경과 탈퇴(일반 사용자만). 로그아웃은 사이드바에 있다. */
export function AccountPage() {
  const { session } = appRoute.useRouteContext()
  const navigate = useNavigate()
  const [isWithdrawing, setIsWithdrawing] = useState(false)

  async function handleWithdrawn() {
    endSession()
    await navigate({ to: '/login' })
  }

  return (
    <div className={styles.page}>
      <PageHeader title="내 계정" />
      <Panel>
        <dl className={styles.info}>
          <dt>ID</dt>
          <dd>{session.loginId}</dd>
          <dt>이름</dt>
          <dd>{session.name}</dd>
          <dt>이메일</dt>
          <dd>{session.email}</dd>
        </dl>
      </Panel>
      <Panel>
        <h2 className={styles.heading}>비밀번호 바꾸기</h2>
        <PasswordChangeForm />
      </Panel>
      {session.role === 'MEMBER' ? (
        <Panel>
          <h2 className={styles.heading}>탈퇴</h2>
          <p className={styles.caution}>
            탈퇴하면 이 계정으로 다시 로그인할 수 없고, 내가 한 예약이 모두 사라집니다.
          </p>
          <Button variant="dangerOutline" onClick={() => setIsWithdrawing(true)}>
            탈퇴
          </Button>
        </Panel>
      ) : null}
      {isWithdrawing ? (
        <WithdrawDialog
          onClose={() => setIsWithdrawing(false)}
          onWithdrawn={() => void handleWithdrawn()}
        />
      ) : null}
    </div>
  )
}
