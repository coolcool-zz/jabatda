import type { ReactNode } from 'react'
import styles from './ErrorAlert.module.css'

type ErrorAlertProps = {
  title: string
  children?: ReactNode
}

export function ErrorAlert({ title, children }: ErrorAlertProps) {
  return (
    <div className={styles.alert} role="alert">
      <span className={styles.mark} aria-hidden="true">
        !
      </span>
      <div>
        <strong className={styles.title}>{title}</strong>
        {children ? <p className={styles.body}>{children}</p> : null}
      </div>
    </div>
  )
}
