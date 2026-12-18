import { useState } from 'react'
import { getRouteApi } from '@tanstack/react-router'
import { AsyncContent } from '../../../components/AsyncContent'
import { Button } from '../../../components/Button'
import { ConfirmDialog } from '../../../components/ConfirmDialog'
import { EmptyMessage } from '../../../components/EmptyMessage'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { InvitationDialog } from '../../../components/InvitationDialog'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { Table } from '../../../components/Table'
import { TagFilter } from '../../../components/TagFilter'
import { TagManagerDialog } from '../../../components/TagManagerDialog'
import { TemporaryPasswordDialog } from '../../../components/TemporaryPasswordDialog'
import { useAsyncData } from '../../../hooks/useAsyncData'
import { errorMessage } from '../../../lib/apiClient'
import { memberInvitationsPath } from '../../../lib/invitations'
import { fetchTags } from '../../../lib/tags'
import { changeMemberRole, deleteMember, fetchMembers, resetMemberPassword } from '../api'
import type { Member, MemberRole } from '../types'
import { MemberRow } from './MemberRow'
import { MemberTagsDialog } from './MemberTagsDialog'
import styles from './MembersPage.module.css'

const tenantRoute = getRouteApi('/app/tenants/$tenantId')

type OpenDialog =
  | { kind: 'memberTags'; member: Member }
  | { kind: 'reset'; member: Member }
  | { kind: 'temporaryPassword'; member: Member; password: string }
  | { kind: 'delete'; member: Member }
  | { kind: 'tags' }
  | { kind: 'invitations' }
  | null

/** O-2 구성원 관리. 역할, 태그, 비밀번호 초기화, 계정 삭제, 구성원 초대 링크를 다룬다. */
export function MembersPage() {
  const { tenant } = tenantRoute.useRouteContext()
  const data = useAsyncData(tenant.id, () =>
    Promise.all([fetchMembers(tenant.id), fetchTags(tenant.id, 'MEMBER')]),
  )
  const [selectedTagIds, setSelectedTagIds] = useState<number[]>([])
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleRoleChange(member: Member, role: MemberRole) {
    setIsBusy(true)
    setError('')
    try {
      await changeMemberRole(tenant.id, member.id, role)
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setIsBusy(false)
      data.reload()
    }
  }

  function handleSaved() {
    setDialog(null)
    data.reload()
  }

  return (
    <div className={styles.page}>
      <PageHeader
        title="구성원 관리"
        description={tenant.name}
        actions={
          <>
            <Button variant="secondary" onClick={() => setDialog({ kind: 'tags' })}>
              태그 관리
            </Button>
            <Button onClick={() => setDialog({ kind: 'invitations' })}>초대 링크</Button>
          </>
        }
      />
      {error ? <ErrorAlert title="처리하지 못했습니다">{error}</ErrorAlert> : null}
      <AsyncContent
        state={data.state}
        errorTitle="구성원을 불러오지 못했습니다"
        onRetry={data.reload}
      >
        {([members, tags]) => {
          const shown =
            selectedTagIds.length === 0
              ? members
              : members.filter((member) =>
                  member.tagIds.some((tagId) => selectedTagIds.includes(tagId)),
                )
          return (
            <>
              {tags.length > 0 ? (
                <TagFilter
                  tags={tags}
                  selectedTagIds={selectedTagIds}
                  onToggle={(tagId) =>
                    setSelectedTagIds((current) =>
                      current.includes(tagId)
                        ? current.filter((id) => id !== tagId)
                        : [...current, tagId],
                    )
                  }
                />
              ) : null}
              <Panel>
                {shown.length === 0 ? (
                  <EmptyMessage>
                    {members.length === 0
                      ? '구성원이 없습니다.'
                      : '고른 태그가 붙은 구성원이 없습니다.'}
                  </EmptyMessage>
                ) : (
                  <Table>
                    <thead>
                      <tr>
                        <th scope="col">ID</th>
                        <th scope="col">이름</th>
                        <th scope="col">이메일</th>
                        <th scope="col">역할</th>
                        <th scope="col">태그</th>
                        <th scope="col">계정 상태</th>
                        <th scope="col">할 수 있는 일</th>
                      </tr>
                    </thead>
                    <tbody>
                      {shown.map((member) => (
                        <MemberRow
                          key={member.id}
                          member={member}
                          tags={tags}
                          isBusy={isBusy}
                          onRoleChange={(role) => void handleRoleChange(member, role)}
                          onEditTags={() => setDialog({ kind: 'memberTags', member })}
                          onResetPassword={() => setDialog({ kind: 'reset', member })}
                          onDelete={() => setDialog({ kind: 'delete', member })}
                        />
                      ))}
                    </tbody>
                  </Table>
                )}
              </Panel>
              {dialog?.kind === 'memberTags' ? (
                <MemberTagsDialog
                  tenantId={tenant.id}
                  member={dialog.member}
                  tags={tags}
                  onClose={() => setDialog(null)}
                  onSaved={handleSaved}
                />
              ) : null}
              {dialog?.kind === 'tags' ? (
                <TagManagerDialog
                  tenantId={tenant.id}
                  target="MEMBER"
                  tags={tags}
                  onChanged={data.reload}
                  onClose={() => setDialog(null)}
                />
              ) : null}
            </>
          )
        }}
      </AsyncContent>
      {dialog?.kind === 'reset' ? (
        <ConfirmDialog
          title="비밀번호 초기화 확인"
          confirmLabel="초기화"
          onConfirm={async () => {
            const password = await resetMemberPassword(tenant.id, dialog.member.id)
            setDialog({ kind: 'temporaryPassword', member: dialog.member, password })
            data.reload()
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.member.name}({dialog.member.loginId})의 비밀번호를 임시 비밀번호로 바꿉니다.
            지금 비밀번호로는 로그인할 수 없게 되고, 잠긴 계정이면 함께 풀립니다.
          </p>
        </ConfirmDialog>
      ) : null}
      {dialog?.kind === 'temporaryPassword' ? (
        <TemporaryPasswordDialog
          owner={`${dialog.member.name}(${dialog.member.loginId})`}
          password={dialog.password}
          onClose={() => setDialog(null)}
        />
      ) : null}
      {dialog?.kind === 'delete' ? (
        <ConfirmDialog
          title="계정 삭제 확인"
          confirmLabel="삭제"
          onConfirm={async () => {
            await deleteMember(tenant.id, dialog.member.id)
            handleSaved()
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.member.name}({dialog.member.loginId})의 계정을 삭제합니다. 삭제된 사람은
            로그인할 수 없고, 그 사람이 한 예약도 모두 사라집니다. 되돌릴 수 없습니다.
          </p>
        </ConfirmDialog>
      ) : null}
      {dialog?.kind === 'invitations' ? (
        <InvitationDialog
          title="구성원 초대 링크"
          guide="이 링크로 가입한 사람은 이 조직의 일반 사용자가 됩니다. 사용 횟수 제한이 없어서, 만료되거나 폐기되기 전까지 여러 사람이 같은 링크로 가입할 수 있습니다. 관리자로 만들려면 가입한 뒤 이 화면에서 역할을 바꿉니다."
          basePath={memberInvitationsPath(tenant.id)}
          timezone={tenant.timezone}
          onClose={() => setDialog(null)}
        />
      ) : null}
    </div>
  )
}
