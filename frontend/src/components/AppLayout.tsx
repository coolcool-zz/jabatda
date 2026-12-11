import type { ReactNode } from 'react'
import { Logo } from './Logo'
import styles from './AppLayout.module.css'

type AppLayoutProps = {
  /** 사이드바에 놓을 메뉴. NavItem을 넣는다. */
  navigation?: ReactNode
  children: ReactNode
}

export function AppLayout({ navigation, children }: AppLayoutProps) {
  return (
    <div className={styles.layout}>
      <header className={styles.sidebar}>
        <Logo size={26} />
        {navigation ? (
          <nav className={styles.navigation} aria-label="주 메뉴">
            {navigation}
          </nav>
        ) : null}
      </header>
      <main className={styles.main}>{children}</main>
    </div>
  )
}
