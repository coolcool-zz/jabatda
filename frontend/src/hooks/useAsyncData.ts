import { useEffect, useState } from 'react'
import type { AsyncState } from '../lib/asyncState'

type Loaded<T> = {
  key: string
  state: AsyncState<T>
}

type AsyncData<T> = {
  state: AsyncState<T>
  /** 다시 불러온다. 다시 불러오는 동안에는 이전 내용을 그대로 보여 준다. */
  reload: () => void
}

/**
 * 서버에서 데이터를 불러온다. `key`가 바뀌면 새로 불러오고, 그동안은 불러오는 중으로 보여 준다.
 * `load`는 `key`가 같은 동안 같은 것을 불러와야 한다.
 */
export function useAsyncData<T>(key: string, load: () => Promise<T>): AsyncData<T> {
  const [loaded, setLoaded] = useState<Loaded<T> | null>(null)
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let isCancelled = false
    load().then(
      (data) => {
        if (!isCancelled) {
          setLoaded({ key, state: { status: 'success', data } })
        }
      },
      (error: unknown) => {
        if (!isCancelled) {
          setLoaded({ key, state: { status: 'error', error } })
        }
      },
    )
    return () => {
      isCancelled = true
    }
    // `load`는 렌더링마다 새로 만들어지는 함수라 의존성에 넣지 않는다. 무엇을 불러올지는 `key`가 정한다.
    // oxlint-disable-next-line react-hooks/exhaustive-deps
  }, [key, version])

  return {
    state: loaded && loaded.key === key ? loaded.state : { status: 'loading' },
    reload: () => setVersion((current) => current + 1),
  }
}
