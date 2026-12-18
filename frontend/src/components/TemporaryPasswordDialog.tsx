import { Button } from './Button'
import { Dialog } from './Dialog'
import formStyles from './Form.module.css'
import styles from './TemporaryPasswordDialog.module.css'

type TemporaryPasswordDialogProps = {
  /** 누구의 임시 비밀번호인지. 예: "김관리 (acme_admin)" */
  owner: string
  password: string
  onClose: () => void
}

/** 계정을 만들거나 비밀번호를 초기화한 뒤 임시 비밀번호를 한 번 보여 준다. */
export function TemporaryPasswordDialog({
  owner,
  password,
  onClose,
}: TemporaryPasswordDialogProps) {
  return (
    <Dialog title="임시 비밀번호" onClose={onClose}>
      <div className={formStyles.form}>
        <p className={formStyles.text}>{owner}의 임시 비밀번호입니다.</p>
        <p className={styles.password}>{password}</p>
        <p className={formStyles.note}>
          이메일은 보내지 않습니다. 본인에게 직접 전달해 주세요. 이 창을 닫으면 다시 볼 수
          없습니다. 본인은 이 비밀번호로 로그인한 뒤 새 비밀번호를 정하게 됩니다.
        </p>
        <div className={formStyles.actions}>
          <Button onClick={onClose}>닫기</Button>
        </div>
      </div>
    </Dialog>
  )
}
