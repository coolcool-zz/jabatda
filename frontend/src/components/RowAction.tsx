import type { ComponentProps } from 'react'
import styles from './RowActions.module.css'

type RowActionProps = Omit<ComponentProps<'button'>, 'className' | 'type'>

/** 목록의 한 줄에 딸린 작은 버튼. */
export function RowAction(buttonProps: RowActionProps) {
  return <button {...buttonProps} type="button" className={styles.action} />
}
