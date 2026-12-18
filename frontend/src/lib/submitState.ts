/** 폼이나 버튼으로 서버에 보내는 일의 상태. */
export type SubmitState =
  | { status: 'idle' }
  | { status: 'submitting' }
  | { status: 'error'; message: string }
