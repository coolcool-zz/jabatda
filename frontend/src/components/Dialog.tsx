import { useEffect, useId, useRef } from 'react'
import type { ReactNode, SyntheticEvent } from 'react'
import styles from './Dialog.module.css'

type DialogProps = {
  title: string
  /** Esc를 누르는 등 닫으려 할 때 불린다. 닫으려면 부모가 이 컴포넌트를 그리지 않으면 된다. */
  onClose: () => void
  children: ReactNode
}

/** 화면 위에 뜨는 대화 상자. 떠 있는 동안 뒤쪽 화면은 조작할 수 없다. */
export function Dialog({ title, onClose, children }: DialogProps) {
  const titleId = useId()
  const dialogRef = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = dialogRef.current
    if (dialog && !dialog.open) {
      dialog.showModal()
    }
  }, [])

  function handleCancel(event: SyntheticEvent<HTMLDialogElement>) {
    event.preventDefault()
    onClose()
  }

  return (
    <dialog
      ref={dialogRef}
      className={styles.dialog}
      aria-labelledby={titleId}
      onCancel={handleCancel}
    >
      <h2 className={styles.title} id={titleId}>
        {title}
      </h2>
      {children}
    </dialog>
  )
}
