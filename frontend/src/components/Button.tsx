import type { ComponentProps } from 'react'
import styles from './Button.module.css'

type ButtonProps = Omit<ComponentProps<'button'>, 'className'> & {
  variant?: 'primary' | 'secondary'
}

export function Button({
  variant = 'primary',
  type = 'button',
  ...buttonProps
}: ButtonProps) {
  return (
    <button
      {...buttonProps}
      type={type}
      className={`${styles.button} ${styles[variant]}`}
    />
  )
}
