import { useNavigate } from '@tanstack/react-router'
import { logout } from '../lib/session'
import styles from './LogoutButton.module.css'

/** 이 기기에서 로그아웃하고 로그인 화면으로 간다. */
export function LogoutButton() {
  const navigate = useNavigate()

  async function handleLogout() {
    // 서버에 알리지 못해도 이 브라우저에서는 로그아웃한다.
    await logout().catch(() => undefined)
    await navigate({ to: '/login' })
  }

  return (
    <button type="button" className={styles.button} onClick={() => void handleLogout()}>
      로그아웃
    </button>
  )
}
