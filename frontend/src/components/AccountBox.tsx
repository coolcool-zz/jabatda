import { Link } from '@tanstack/react-router'
import type { Role, Session } from '../lib/session'
import { LogoutButton } from './LogoutButton'
import styles from './AccountBox.module.css'

const ROLE_NAMES: Record<Role, string> = {
  SYSTEM_ADMIN: '전체 관리자',
  ADMIN: '조직 관리자',
  MEMBER: '일반 사용자',
}

type AccountBoxProps = {
  session: Session
}

/** 사이드바 아래쪽의 로그인한 사람 표시. 이름을 누르면 내 계정으로 가고, 옆에 로그아웃 버튼이 있다. */
export function AccountBox({ session }: AccountBoxProps) {
  return (
    <div className={styles.row}>
      <Link className={styles.box} to="/account" aria-label={`${session.name}, 내 계정으로 가기`}>
        <span className={styles.name}>{session.name}</span>
        <span className={styles.detail}>
          {session.tenant ? `${session.tenant.name} · ` : ''}
          {ROLE_NAMES[session.role]}
        </span>
      </Link>
      <LogoutButton />
    </div>
  )
}
