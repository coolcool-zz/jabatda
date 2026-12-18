import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { errorMessage } from '../../../lib/apiClient'
import type { SubmitState } from '../../../lib/submitState'
import { TagChip } from '../../../components/TagChip'
import type { Tag } from '../../../lib/tags'
import { setMemberTags } from '../api'
import type { Member } from '../types'

type MemberTagsDialogProps = {
  tenantId: string
  member: Member
  tags: Tag[]
  onClose: () => void
  onSaved: () => void
}

/** 구성원에 태그를 붙이고 뗀다. 한 사람에게 여러 개를 붙일 수 있다. */
export function MemberTagsDialog({
  tenantId,
  member,
  tags,
  onClose,
  onSaved,
}: MemberTagsDialogProps) {
  const [tagIds, setTagIds] = useState(member.tagIds)
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  function handleToggle(tagId: number) {
    setTagIds((current) =>
      current.includes(tagId) ? current.filter((id) => id !== tagId) : [...current, tagId],
    )
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setSubmit({ status: 'submitting' })
    try {
      await setMemberTags(tenantId, member.id, tagIds)
      onSaved()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <Dialog title={`${member.name}의 태그`} onClose={onClose}>
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        {tags.length === 0 ? (
          <p className={formStyles.note}>
            구성원용 태그가 없습니다. 태그 관리에서 먼저 만들어 주세요.
          </p>
        ) : (
          <fieldset className={formStyles.checks}>
            <legend>붙일 태그</legend>
            {tags.map((tag) => (
              <label key={tag.id} className={formStyles.check}>
                <input
                  type="checkbox"
                  checked={tagIds.includes(tag.id)}
                  onChange={() => handleToggle(tag.id)}
                />
                <TagChip tag={tag} />
              </label>
            ))}
          </fieldset>
        )}
        {submit.status === 'error' ? (
          <ErrorAlert title="저장하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button type="submit" disabled={submit.status === 'submitting' || tags.length === 0}>
            {submit.status === 'submitting' ? '저장하는 중…' : '저장'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
