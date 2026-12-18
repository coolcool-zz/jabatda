import type { ReactNode } from 'react'
import styles from './RowActions.module.css'

type RowActionsProps = {
  /** RowAction들. */
  children: ReactNode
}

/** 목록의 한 줄에 딸린 작은 버튼들의 묶음. */
export function RowActions({ children }: RowActionsProps) {
  return <div className={styles.actions}>{children}</div>
}
