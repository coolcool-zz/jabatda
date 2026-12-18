/** 서버에서 불러오는 데이터의 상태. */
export type AsyncState<T> =
  | { status: 'loading' }
  | { status: 'error'; error: unknown }
  | { status: 'success'; data: T }
