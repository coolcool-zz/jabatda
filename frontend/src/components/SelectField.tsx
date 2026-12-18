import { useId } from 'react'
import type { ComponentProps } from 'react'
import styles from './TextField.module.css'

type SelectFieldProps = Omit<ComponentProps<'select'>, 'id' | 'className'> & {
  label: string
}

/** 이름표가 붙은 선택 상자. 선택지는 `<option>`으로 넣는다. */
export function SelectField({ label, children, ...selectProps }: SelectFieldProps) {
  const id = useId()

  return (
    <div className={styles.field}>
      <label className={styles.label} htmlFor={id}>
        {label}
      </label>
      <select {...selectProps} id={id} className={styles.input}>
        {children}
      </select>
    </div>
  )
}
