import type { ReactNode } from 'react'
import styles from './Table.module.css'

type TableProps = {
  /** `<thead>`와 `<tbody>`. */
  children: ReactNode
}

/** 목록 화면이 함께 쓰는 표. 좁은 화면에서는 옆으로 넘겨 본다. */
export function Table({ children }: TableProps) {
  return (
    <div className={styles.scroll}>
      <table className={styles.table}>{children}</table>
    </div>
  )
}
