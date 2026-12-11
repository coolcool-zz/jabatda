import { useSyncExternalStore } from 'react'

function subscribe(onChange: () => void) {
  window.addEventListener('hashchange', onChange)
  return () => window.removeEventListener('hashchange', onChange)
}

function getHash() {
  return window.location.hash
}

/** 주소의 # 뒷부분을 돌려준다. 바뀌면 다시 렌더링된다. */
export function useLocationHash() {
  return useSyncExternalStore(subscribe, getHash)
}
