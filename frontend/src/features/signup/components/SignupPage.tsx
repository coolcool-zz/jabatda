import { useState } from 'react'
import { Link, getRouteApi } from '@tanstack/react-router'
import { Button } from '../../../components/Button'
import { CenteredPage } from '../../../components/CenteredPage'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { useAsyncData } from '../../../hooks/useAsyncData'
import { ApiError, errorMessage } from '../../../lib/apiClient'
import { fetchInvitation } from '../api'
import { SignupForm } from './SignupForm'
import styles from './SignupPage.module.css'

const inviteRoute = getRouteApi('/invite/$code')

/** G-2 회원가입. 초대 링크로 들어왔을 때 열린다. */
export function SignupPage() {
  const { code } = inviteRoute.useParams()
  const { session } = inviteRoute.useRouteContext()
  const invitation = useAsyncData(code, () => fetchInvitation(code))
  const [isSignedUp, setIsSignedUp] = useState(false)

  function renderContent() {
    // 가입은 항상 새 계정을 만드는 일이라, 이미 로그인한 사람에게는 입력란을 보여 주지 않는다.
    if (session) {
      return (
        <div className={styles.message}>
          <p>이미 로그인되어 있습니다. 초대 링크로 가입하면 새 계정이 만들어집니다.</p>
          <Link className={styles.link} to="/">
            홈으로
          </Link>
        </div>
      )
    }
    if (isSignedUp) {
      return (
        <div className={styles.message}>
          <p>가입했습니다. 방금 정한 ID와 비밀번호로 로그인해 주세요.</p>
          <Link className={styles.link} to="/login">
            로그인하러 가기
          </Link>
        </div>
      )
    }
    if (invitation.state.status === 'loading') {
      return <p>초대 링크를 확인하는 중…</p>
    }
    if (invitation.state.status === 'error') {
      const { error } = invitation.state
      // 없는 링크, 만료된 링크, 폐기된 링크, 이미 쓰인 링크를 구분하지 않고 같은 안내를 보여 준다.
      if (error instanceof ApiError && error.status === 404) {
        return (
          <div className={styles.message}>
            <p>쓸 수 없는 링크입니다. 초대한 사람에게 새 링크를 요청해 주세요.</p>
          </div>
        )
      }
      return (
        <div className={styles.message}>
          <ErrorAlert title="초대 링크를 확인하지 못했습니다">{errorMessage(error)}</ErrorAlert>
          <Button variant="secondary" onClick={invitation.reload}>
            다시 시도
          </Button>
        </div>
      )
    }
    return (
      <SignupForm
        code={code}
        invitation={invitation.state.data}
        onSignedUp={() => setIsSignedUp(true)}
      />
    )
  }

  return <CenteredPage title="회원가입">{renderContent()}</CenteredPage>
}
