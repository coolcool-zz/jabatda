import { useState } from 'react'
import type { FormEvent } from 'react'
import { errorMessage } from '../lib/apiClient'
import { TAG_NAME_MAX_LENGTH, createTag, deleteTag, renameTag } from '../lib/tags'
import type { Tag, TagTarget } from '../lib/tags'
import { Button } from './Button'
import { Dialog } from './Dialog'
import { ErrorAlert } from './ErrorAlert'
import { RowAction } from './RowAction'
import { RowActions } from './RowActions'
import { TextField } from './TextField'
import formStyles from './Form.module.css'
import styles from './ManagerDialog.module.css'

const TARGET_NAMES: Record<TagTarget, string> = {
  RESOURCE: '자원',
  MEMBER: '구성원',
}

/** 줄 하나를 고치거나 지우려는 중인 상태. */
type RowMode =
  | { kind: 'none' }
  | { kind: 'renaming'; tagId: number; name: string }
  | { kind: 'deleting'; tagId: number }

type TagManagerDialogProps = {
  tenantId: string
  target: TagTarget
  tags: Tag[]
  /** 태그를 만들거나 고치거나 지웠다. 부모가 목록을 다시 불러온다. */
  onChanged: () => void
  onClose: () => void
}

/** 태그를 만들고, 이름을 바꾸고, 지운다. */
export function TagManagerDialog({
  tenantId,
  target,
  tags,
  onChanged,
  onClose,
}: TagManagerDialogProps) {
  const [mode, setMode] = useState<RowMode>({ kind: 'none' })
  const [newName, setNewName] = useState('')
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState('')
  const targetName = TARGET_NAMES[target]

  async function run(action: () => Promise<unknown>, onDone: () => void) {
    setIsBusy(true)
    setError('')
    try {
      await action()
      onDone()
      onChanged()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setIsBusy(false)
    }
  }

  function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    void run(
      () => createTag(tenantId, target, newName),
      () => setNewName(''),
    )
  }

  function handleRename(tagId: number, name: string) {
    void run(
      () => renameTag(tenantId, tagId, name),
      () => setMode({ kind: 'none' }),
    )
  }

  function handleDelete(tagId: number) {
    void run(
      () => deleteTag(tenantId, tagId),
      () => setMode({ kind: 'none' }),
    )
  }

  return (
    <Dialog title={`${targetName}용 태그 관리`} onClose={onClose}>
      <div className={formStyles.form}>
        {tags.length === 0 ? (
          <p className={formStyles.note}>아직 태그가 없습니다.</p>
        ) : (
          <ul className={styles.list}>
            {tags.map((tag) => {
              if (mode.kind === 'renaming' && mode.tagId === tag.id) {
                return (
                  <li key={tag.id}>
                    <form
                      className={styles.item}
                      onSubmit={(event) => {
                        event.preventDefault()
                        handleRename(tag.id, mode.name)
                      }}
                    >
                      <input
                        className={styles.input}
                        aria-label={`${tag.name} 태그의 새 이름`}
                        value={mode.name}
                        onChange={(event) => setMode({ ...mode, name: event.target.value })}
                        maxLength={TAG_NAME_MAX_LENGTH}
                        required
                      />
                      <RowActions>
                        <RowAction onClick={() => setMode({ kind: 'none' })}>그만두기</RowAction>
                        <RowAction disabled={isBusy} onClick={() => handleRename(tag.id, mode.name)}>
                          저장
                        </RowAction>
                      </RowActions>
                    </form>
                  </li>
                )
              }
              if (mode.kind === 'deleting' && mode.tagId === tag.id) {
                return (
                  <li key={tag.id} className={styles.item}>
                    <span className={styles.grow}>
                      {tag.name}
                      <span className={styles.meta}>
                        지우면 {targetName}에 붙어 있던 기록도 함께 지워집니다. {targetName}{' '}
                        자체는 남습니다.
                      </span>
                    </span>
                    <RowActions>
                      <RowAction onClick={() => setMode({ kind: 'none' })}>그만두기</RowAction>
                      <RowAction disabled={isBusy} onClick={() => handleDelete(tag.id)}>
                        지우기
                      </RowAction>
                    </RowActions>
                  </li>
                )
              }
              return (
                <li key={tag.id} className={styles.item}>
                  <span className={styles.grow}>{tag.name}</span>
                  <RowActions>
                    <RowAction
                      onClick={() => setMode({ kind: 'renaming', tagId: tag.id, name: tag.name })}
                    >
                      이름 바꾸기
                    </RowAction>
                    <RowAction onClick={() => setMode({ kind: 'deleting', tagId: tag.id })}>
                      지우기
                    </RowAction>
                  </RowActions>
                </li>
              )
            })}
          </ul>
        )}
        <form className={styles.inline} onSubmit={handleCreate}>
          <TextField
            label={`새 태그 이름 (${TAG_NAME_MAX_LENGTH}자까지)`}
            value={newName}
            onChange={(event) => setNewName(event.target.value)}
            maxLength={TAG_NAME_MAX_LENGTH}
            required
          />
          <Button type="submit" disabled={isBusy}>
            만들기
          </Button>
        </form>
        <p className={formStyles.note}>
          이름을 바꿔도 {targetName}에 붙어 있던 것은 그대로입니다. {targetName}용 태그끼리는
          이름이 겹칠 수 없습니다.
        </p>
        {error ? <ErrorAlert title="처리하지 못했습니다">{error}</ErrorAlert> : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
        </div>
      </div>
    </Dialog>
  )
}
