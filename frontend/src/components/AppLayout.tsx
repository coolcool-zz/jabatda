import type { ReactNode } from 'react'
import { Logo } from './Logo'
import styles from './AppLayout.module.css'

type AppLayoutProps = {
  /** 사이드바에 놓을 메뉴. NavItem을 넣는다. */
  navigation?: ReactNode
  /** 사이드바 아래쪽에 놓을 내용. 로그인한 사람과 로그아웃 버튼 등. */
  footer?: ReactNode
  children: ReactNode
}

export function AppLayout({ navigation, footer, children }: AppLayoutProps) {
  return (
    <div className={styles.layout}>
      <header className={styles.sidebar}>
        <Logo size={26} />
        {navigation ? (
          <nav className={styles.navigation} aria-label="주 메뉴">
            {navigation}
          </nav>
        ) : null}
        {footer ? <div className={styles.footer}>{footer}</div> : null}
      </header>
      <main className={styles.main}>{children}</main>
    </div>
  )
}
