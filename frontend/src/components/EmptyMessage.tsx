import type { ReactNode } from 'react'
import styles from './AsyncContent.module.css'

type EmptyMessageProps = {
  children: ReactNode
}

/** 보여 줄 것이 없을 때의 안내. */
export function EmptyMessage({ children }: EmptyMessageProps) {
  return <p className={styles.message}>{children}</p>
}
