import { RowAction } from '../../../components/RowAction'
import { RowActions } from '../../../components/RowActions'
import { TagChip } from '../../../components/TagChip'
import type { Tag } from '../../../lib/tags'
import type { Member, MemberRole } from '../types'
import styles from './MembersPage.module.css'

type MemberRowProps = {
  member: Member
  tags: Tag[]
  isBusy: boolean
  onRoleChange: (role: MemberRole) => void
  onEditTags: () => void
  onResetPassword: () => void
  onDelete: () => void
}

/** 구성원 목록의 한 줄. */
export function MemberRow({
  member,
  tags,
  isBusy,
  onRoleChange,
  onEditTags,
  onResetPassword,
  onDelete,
}: MemberRowProps) {
  const ownTags = tags.filter((tag) => member.tagIds.includes(tag.id))

  return (
    <tr>
      <td>
        {member.loginId}
        {member.isSelf ? <span className={styles.self}>(나)</span> : null}
      </td>
      <td>{member.name}</td>
      <td>{member.email}</td>
      <td>
        <select
          className={styles.role}
          aria-label={`${member.name}의 역할`}
          value={member.role}
          disabled={isBusy}
          onChange={(event) => onRoleChange(event.target.value === 'ADMIN' ? 'ADMIN' : 'MEMBER')}
        >
          <option value="ADMIN">조직 관리자</option>
          <option value="MEMBER">일반 사용자</option>
        </select>
      </td>
      <td>
        <div className={styles.tags}>
          {ownTags.map((tag) => (
            <TagChip key={tag.id} tag={tag} />
          ))}
        </div>
      </td>
      <td>{member.isLocked ? <span className={styles.locked}>잠김</span> : null}</td>
      <td>
        <RowActions>
          <RowAction onClick={onEditTags}>태그</RowAction>
          <RowAction onClick={onResetPassword}>비밀번호 초기화</RowAction>
          {/* 자기 계정은 스스로 삭제할 수 없다. 한 명뿐인 관리자인지는 서버가 판단한다. */}
          {member.isSelf ? null : <RowAction onClick={onDelete}>삭제</RowAction>}
        </RowActions>
      </td>
    </tr>
  )
}
