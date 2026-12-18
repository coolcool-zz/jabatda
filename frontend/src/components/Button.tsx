import type { ComponentProps } from 'react'
import styles from './Button.module.css'

type ButtonProps = Omit<ComponentProps<'button'>, 'className'> & {
  /**
   * `danger`는 되돌릴 수 없는 일을 실제로 일으키는 마지막 버튼에, `dangerOutline`은 그 확인 창을
   * 여는 버튼에 쓴다.
   */
  variant?: 'primary' | 'secondary' | 'danger' | 'dangerOutline'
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
