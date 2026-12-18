import type { Tag } from '../lib/tags'
import styles from './TagFilter.module.css'

type TagFilterProps = {
  tags: Tag[]
  selectedTagIds: number[]
  onToggle: (tagId: number) => void
}

/** 태그로 걸러 본다. 아무것도 고르지 않으면 모두 보인다. */
export function TagFilter({ tags, selectedTagIds, onToggle }: TagFilterProps) {
  return (
    <div className={styles.filter} role="group" aria-label="태그로 걸러 보기">
      <span className={styles.caption}>태그</span>
      {tags.map((tag) => (
        <button
          key={tag.id}
          type="button"
          className={styles.tag}
          data-tag-color={tag.color}
          aria-pressed={selectedTagIds.includes(tag.id)}
          onClick={() => onToggle(tag.id)}
        >
          {tag.name}
        </button>
      ))}
    </div>
  )
}
