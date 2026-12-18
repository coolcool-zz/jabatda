import { Link } from '@tanstack/react-router'
import styles from './MessagePage.module.css'

/** 없는 주소이거나 볼 권한이 없는 화면일 때, 주소를 바꾸지 않고 그 자리에 보여 준다. */
export function NotFoundPage() {
  return (
    <div className={styles.page}>
      <h1 className={styles.title}>페이지를 찾을 수 없습니다</h1>
      <p className={styles.body}>주소가 잘못되었거나 볼 수 없는 화면입니다.</p>
      <Link className={styles.home} to="/">
        홈으로
      </Link>
    </div>
  )
}
