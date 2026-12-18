import { useState } from 'react'
import { AsyncContent } from '../../../components/AsyncContent'
import { Button } from '../../../components/Button'
import { ConfirmDialog } from '../../../components/ConfirmDialog'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { RowAction } from '../../../components/RowAction'
import { RowActions } from '../../../components/RowActions'
import { Table } from '../../../components/Table'
import { TemporaryPasswordDialog } from '../../../components/TemporaryPasswordDialog'
import { useAsyncData } from '../../../hooks/useAsyncData'
import { deleteSystemAdmin, fetchSystemAdmins, resetSystemAdminPassword } from '../api'
import type { SystemAdmin } from '../types'
import { CreateSystemAdminDialog } from './CreateSystemAdminDialog'
import styles from './SystemAdminsPage.module.css'

type OpenDialog =
  | { kind: 'create' }
  | { kind: 'reset'; admin: SystemAdmin }
  | { kind: 'temporaryPassword'; owner: string; password: string }
  | { kind: 'delete'; admin: SystemAdmin }
  | null

/** P-2 전체 관리자 계정. 계정을 만들고, 다른 전체 관리자의 비밀번호를 초기화하거나 계정을 삭제한다. */
export function SystemAdminsPage() {
  const admins = useAsyncData('system-admins', fetchSystemAdmins)
  const [dialog, setDialog] = useState<OpenDialog>(null)

  return (
    <div className={styles.page}>
      <PageHeader
        title="전체 관리자 계정"
        actions={<Button onClick={() => setDialog({ kind: 'create' })}>전체 관리자 만들기</Button>}
      />
      <Panel>
        <AsyncContent
          state={admins.state}
          errorTitle="전체 관리자 계정을 불러오지 못했습니다"
          onRetry={admins.reload}
        >
          {(list) => (
            <Table>
              <thead>
                <tr>
                  <th scope="col">ID</th>
                  <th scope="col">이름</th>
                  <th scope="col">이메일</th>
                  <th scope="col">계정 상태</th>
                  <th scope="col">할 수 있는 일</th>
                </tr>
              </thead>
              <tbody>
                {list.map((admin) => (
                  <tr key={admin.userId}>
                    <td>
                      {admin.loginId}
                      {admin.isSelf ? <span className={styles.mark}>(나)</span> : null}
                      {admin.isInitial ? <span className={styles.mark}>(최초 계정)</span> : null}
                    </td>
                    <td>{admin.name}</td>
                    <td>{admin.email}</td>
                    <td>{admin.isLocked ? <span className={styles.locked}>잠김</span> : null}</td>
                    <td>
                      {/* 초기화와 삭제는 다른 전체 관리자에게만 한다. 최초 계정은 삭제할 수 없다. */}
                      {admin.isSelf ? null : (
                        <RowActions>
                          <RowAction onClick={() => setDialog({ kind: 'reset', admin })}>
                            비밀번호 초기화
                          </RowAction>
                          {admin.isInitial ? null : (
                            <RowAction onClick={() => setDialog({ kind: 'delete', admin })}>
                              삭제
                            </RowAction>
                          )}
                        </RowActions>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </Table>
          )}
        </AsyncContent>
      </Panel>
      {dialog?.kind === 'create' ? (
        <CreateSystemAdminDialog
          onClose={() => setDialog(null)}
          onCreated={(owner, password) => {
            admins.reload()
            setDialog({ kind: 'temporaryPassword', owner, password })
          }}
        />
      ) : null}
      {dialog?.kind === 'reset' ? (
        <ConfirmDialog
          title="비밀번호 초기화 확인"
          confirmLabel="초기화"
          onConfirm={async () => {
            const password = await resetSystemAdminPassword(dialog.admin.userId)
            admins.reload()
            setDialog({
              kind: 'temporaryPassword',
              owner: `${dialog.admin.name}(${dialog.admin.loginId})`,
              password,
            })
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.admin.name}({dialog.admin.loginId})의 비밀번호를 임시 비밀번호로 바꿉니다. 지금
            비밀번호로는 로그인할 수 없게 되고, 잠긴 계정이면 함께 풀립니다.
          </p>
        </ConfirmDialog>
      ) : null}
      {dialog?.kind === 'temporaryPassword' ? (
        <TemporaryPasswordDialog
          owner={dialog.owner}
          password={dialog.password}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog?.kind === 'delete' ? (
        <ConfirmDialog
          title="계정 삭제 확인"
          confirmLabel="삭제"
          onConfirm={async () => {
            await deleteSystemAdmin(dialog.admin.userId)
            admins.reload()
            setDialog(null)
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.admin.name}({dialog.admin.loginId})의 전체 관리자 계정을 삭제합니다. 삭제된
            사람은 로그인할 수 없습니다. 되돌릴 수 없습니다.
          </p>
        </ConfirmDialog>
      ) : null}
    </div>
  )
}
