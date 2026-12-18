import type { ReactNode } from 'react'
import { errorMessage } from '../lib/apiClient'
import type { AsyncState } from '../lib/asyncState'
import { Button } from './Button'
import { ErrorAlert } from './ErrorAlert'
import styles from './AsyncContent.module.css'

type AsyncContentProps<T> = {
  state: AsyncState<T>
  /** 불러오지 못했을 때의 제목. 예: "자원을 불러오지 못했습니다" */
  errorTitle: string
  onRetry: () => void
  /** 불러온 데이터로 내용을 그린다. */
  children: (data: T) => ReactNode
}

/** 불러오는 중, 불러오지 못함, 불러옴을 나눠 보여 준다. */
export function AsyncContent<T>({ state, errorTitle, onRetry, children }: AsyncContentProps<T>) {
  if (state.status === 'loading') {
    return <p className={styles.message}>불러오는 중…</p>
  }
  if (state.status === 'error') {
    return (
      <div className={styles.error}>
        <ErrorAlert title={errorTitle}>{errorMessage(state.error)}</ErrorAlert>
        <Button variant="secondary" onClick={onRetry}>
          다시 시도
        </Button>
      </div>
    )
  }
  return children(state.data)
}
