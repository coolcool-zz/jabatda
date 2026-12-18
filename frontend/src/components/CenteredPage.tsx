import type { ReactNode } from 'react'
import { Logo } from './Logo'
import { Panel } from './Panel'
import styles from './CenteredPage.module.css'

type CenteredPageProps = {
  title: string
  children: ReactNode
  /** 카드 아래에 놓을 내용. */
  below?: ReactNode
}

/** 메뉴 없이 화면 가운데에 카드 하나를 두는 틀. 로그인, 회원가입, 새 비밀번호 설정이 쓴다. */
export function CenteredPage({ title, children, below }: CenteredPageProps) {
  return (
    <main className={styles.page}>
      <Logo size={34} />
      <div className={styles.card}>
        <Panel>
          <h1 className={styles.title}>{title}</h1>
          {children}
        </Panel>
      </div>
      {below}
    </main>
  )
}
