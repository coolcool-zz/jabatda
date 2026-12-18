import { RowAction } from '../../../components/RowAction'
import { RowActions } from '../../../components/RowActions'
import type { ReservationRule } from '../../../lib/reservationSlots'
import type { Tag } from '../../../lib/tags'
import { ruleText } from '../ruleText'
import type { ManagedResource } from '../types'
import styles from './ResourceList.module.css'

type ResourceItemProps = {
  resource: ManagedResource
  /** 오늘 적용되는 예약 설정. */
  todayRule: ReservationRule
  /** 바뀌기로 되어 있는 설정의 안내. 없으면 `null`. 예: "내일부터 1시간 단위, 09:00~18:00" */
  nextRuleText: string | null
  tags: Tag[]
  /** 순서를 바꿀 수 있는가. 태그로 걸러 보는 중에는 바꿀 수 없다. */
  canReorder: boolean
  isFirst: boolean
  isLast: boolean
  isDragging: boolean
  isDropTarget: boolean
  isBusy: boolean
  onMove: (direction: -1 | 1) => void
  onDragStart: () => void
  onDragEnter: () => void
  onDragEnd: () => void
  onDrop: () => void
  onEdit: () => void
  onToggleActive: () => void
  onDelete: () => void
}

/** 자원 목록의 한 줄. 끌어서 순서를 바꾸고, 위아래 버튼으로도 옮길 수 있다. */
export function ResourceItem({
  resource,
  todayRule,
  nextRuleText,
  tags,
  canReorder,
  isFirst,
  isLast,
  isDragging,
  isDropTarget,
  isBusy,
  onMove,
  onDragStart,
  onDragEnter,
  onDragEnd,
  onDrop,
  onEdit,
  onToggleActive,
  onDelete,
}: ResourceItemProps) {
  const classNames = [
    styles.item,
    resource.isActive ? '' : styles.inactive,
    isDragging ? styles.dragging : '',
    isDropTarget ? styles.over : '',
  ]
  const ownTags = tags.filter((tag) => resource.tagIds.includes(tag.id))

  return (
    <li
      className={classNames.filter(Boolean).join(' ')}
      draggable={canReorder}
      onDragStart={(event) => {
        event.dataTransfer.effectAllowed = 'move'
        onDragStart()
      }}
      onDragEnter={onDragEnter}
      onDragOver={(event) => event.preventDefault()}
      onDragEnd={onDragEnd}
      onDrop={(event) => {
        event.preventDefault()
        onDrop()
      }}
    >
      <div className={styles.moves}>
        <RowAction
          aria-label={`${resource.name} 위로 옮기기`}
          disabled={!canReorder || isFirst || isBusy}
          onClick={() => onMove(-1)}
        >
          ↑
        </RowAction>
        <RowAction
          aria-label={`${resource.name} 아래로 옮기기`}
          disabled={!canReorder || isLast || isBusy}
          onClick={() => onMove(1)}
        >
          ↓
        </RowAction>
      </div>
      <div className={styles.body}>
        <p className={styles.name}>
          {resource.name}
          <span className={styles.state}>{resource.isActive ? '활성' : '비활성'}</span>
        </p>
        {resource.description ? <p className={styles.line}>{resource.description}</p> : null}
        <p className={styles.line}>{ruleText(todayRule)}</p>
        {nextRuleText ? <p className={styles.next}>{nextRuleText}</p> : null}
        {ownTags.length > 0 ? (
          <div className={styles.tags}>
            {ownTags.map((tag) => (
              <span key={tag.id} className={styles.tag}>
                {tag.name}
              </span>
            ))}
          </div>
        ) : null}
      </div>
      <RowActions>
        <RowAction onClick={onEdit}>수정</RowAction>
        <RowAction disabled={isBusy} onClick={onToggleActive}>
          {resource.isActive ? '비활성으로' : '활성으로'}
        </RowAction>
        <RowAction disabled={isBusy} onClick={onDelete}>
          삭제
        </RowAction>
      </RowActions>
    </li>
  )
}
