import { useState } from 'react'
import { Link } from '@tanstack/react-router'
import { AsyncContent } from '../../../components/AsyncContent'
import { Button } from '../../../components/Button'
import { ConfirmDialog } from '../../../components/ConfirmDialog'
import { EmptyMessage } from '../../../components/EmptyMessage'
import { InvitationDialog } from '../../../components/InvitationDialog'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { RowAction } from '../../../components/RowAction'
import { RowActions } from '../../../components/RowActions'
import { Table } from '../../../components/Table'
import { TemporaryPasswordDialog } from '../../../components/TemporaryPasswordDialog'
import { useTenants } from '../../../hooks/useTenants'
import { TENANT_INVITATIONS_PATH } from '../../../lib/invitations'
import type { Tenant } from '../../../lib/session'
import { notifyTenantsChanged } from '../../../lib/tenants'
import { deleteTenant } from '../api'
import { CreateTenantDialog } from './CreateTenantDialog'
import styles from './TenantAdminPage.module.css'

type OpenDialog =
  | { kind: 'create' }
  | { kind: 'temporaryPassword'; owner: string; password: string }
  | { kind: 'delete'; tenant: Tenant }
  | { kind: 'invitations' }
  | null

/** P-1 조직 관리. 조직을 보고, 직접 만들고, 삭제하고, 조직 생성 초대 링크를 관리한다. */
export function TenantAdminPage() {
  const tenants = useTenants()
  const [dialog, setDialog] = useState<OpenDialog>(null)

  return (
    <div className={styles.page}>
      <PageHeader
        title="조직 관리"
        actions={
          <>
            <Button variant="secondary" onClick={() => setDialog({ kind: 'invitations' })}>
              조직 생성 초대 링크
            </Button>
            <Button onClick={() => setDialog({ kind: 'create' })}>조직 직접 만들기</Button>
          </>
        }
      />
      <Panel>
        <AsyncContent
          state={tenants}
          errorTitle="조직을 불러오지 못했습니다"
          onRetry={notifyTenantsChanged}
        >
          {(list) =>
            list.length === 0 ? (
              <EmptyMessage>조직이 없습니다.</EmptyMessage>
            ) : (
              <Table>
                <thead>
                  <tr>
                    <th scope="col">조직 ID</th>
                    <th scope="col">조직명</th>
                    <th scope="col">시간대</th>
                    <th scope="col">할 수 있는 일</th>
                  </tr>
                </thead>
                <tbody>
                  {list.map((tenant) => (
                    <tr key={tenant.id}>
                      <td>{tenant.id}</td>
                      <td>{tenant.name}</td>
                      <td>{tenant.timezone}</td>
                      <td>
                        <RowActions>
                          <Link
                            className={styles.enter}
                            to="/tenants/$tenantId/reservations"
                            params={{ tenantId: tenant.id }}
                          >
                            들어가기
                          </Link>
                          <RowAction onClick={() => setDialog({ kind: 'delete', tenant })}>
                            삭제
                          </RowAction>
                        </RowActions>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </Table>
            )
          }
        </AsyncContent>
      </Panel>
      {dialog?.kind === 'create' ? (
        <CreateTenantDialog
          onClose={() => setDialog(null)}
          onCreated={(owner, password) => {
            notifyTenantsChanged()
            setDialog({ kind: 'temporaryPassword', owner, password })
          }}
        />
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
          title="조직 삭제 확인"
          confirmLabel="삭제"
          onConfirm={async () => {
            await deleteTenant(dialog.tenant.id)
            notifyTenantsChanged()
            setDialog(null)
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.tenant.name}({dialog.tenant.id})을(를) 삭제하면 그 조직의 구성원 계정, 자원,
            태그, 예약, 초대 링크가 모두 함께 사라집니다. 되돌릴 수 없습니다.
          </p>
        </ConfirmDialog>
      ) : null}
      {dialog?.kind === 'invitations' ? (
        <InvitationDialog
          title="조직 생성 초대 링크"
          guide="이 링크로 들어온 사람은 가입하면서 새 조직을 만들고 그 조직의 첫 관리자가 됩니다. 한 번만 쓸 수 있어서, 한 사람이 가입하면 더 쓸 수 없습니다."
          basePath={TENANT_INVITATIONS_PATH}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </div>
  )
}
