import styles from './ColorSwatch.module.css'

type ColorSwatchProps = {
  name: string
  /** tokens.css의 변수 이름. 예: "--color-deep" */
  token: string
  hex: string
}

export function ColorSwatch({ name, token, hex }: ColorSwatchProps) {
  return (
    <div className={styles.swatch}>
      <div className={styles.color} style={{ background: `var(${token})` }} />
      <strong className={styles.name}>{name}</strong>
      <code className={styles.code}>{token}</code>
      <code className={styles.code}>{hex}</code>
    </div>
  )
}
