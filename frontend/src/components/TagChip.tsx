import type { Tag } from '../lib/tags'
import styles from './TagChip.module.css'

type TagChipProps = {
  tag: Pick<Tag, 'name' | 'color'>
}

/** 태그 하나를 그 태그의 색으로 보여 준다. */
export function TagChip({ tag }: TagChipProps) {
  return (
    <span className={styles.chip} data-tag-color={tag.color}>
      {tag.name}
    </span>
  )
}
