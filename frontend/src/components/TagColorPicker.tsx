import { TAG_COLORS } from '../lib/tags'
import type { TagColor } from '../lib/tags'
import styles from './TagColorPicker.module.css'

type TagColorPickerProps = {
  /** 같은 화면에 고르는 곳이 여럿 있을 때 서로 섞이지 않게 하는 이름. */
  name: string
  legend: string
  value: TagColor
  onChange: (color: TagColor) => void
}

/** 태그 색을 하나 고른다. */
export function TagColorPicker({ name, legend, value, onChange }: TagColorPickerProps) {
  return (
    <fieldset className={styles.picker}>
      <legend className={styles.legend}>{legend}</legend>
      {TAG_COLORS.map(({ color, label }) => (
        <label key={color} className={styles.option} data-tag-color={color} title={label}>
          <input
            className={styles.radio}
            type="radio"
            name={name}
            aria-label={label}
            checked={value === color}
            onChange={() => onChange(color)}
          />
          <span className={styles.swatch} aria-hidden="true">
            가
          </span>
        </label>
      ))}
    </fieldset>
  )
}
