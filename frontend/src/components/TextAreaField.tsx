import { useId } from 'react'
import type { ComponentProps } from 'react'
import styles from './TextField.module.css'

type TextAreaFieldProps = Omit<ComponentProps<'textarea'>, 'id' | 'className'> & {
  label: string
}

/** 이름표가 붙은 여러 줄 입력란. */
export function TextAreaField({ label, ...textAreaProps }: TextAreaFieldProps) {
  const id = useId()

  return (
    <div className={styles.field}>
      <label className={styles.label} htmlFor={id}>
        {label}
      </label>
      <textarea {...textAreaProps} id={id} className={styles.input} />
    </div>
  )
}
