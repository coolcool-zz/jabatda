import styles from './Logo.module.css'

type LogoProps = {
  /** 로고가 놓이는 바탕. 어두운 바탕이면 'onDark'. */
  tone?: 'onLight' | 'onDark'
  /** 심볼 한 변의 길이(px). 글자 크기는 여기에 맞춰진다. */
  size?: number
  /** 예약 완료처럼 성공을 알리는 순간에만 느낌표를 붙인다. */
  hasExclamation?: boolean
}

export function Logo({
  tone = 'onLight',
  size = 28,
  hasExclamation = false,
}: LogoProps) {
  const className =
    tone === 'onDark' ? `${styles.logo} ${styles.onDark}` : styles.logo

  return (
    <span className={className} style={{ fontSize: size * 0.72 }}>
      <svg viewBox="0 0 100 100" width={size} height={size} aria-hidden="true">
        <g
          className={styles.frame}
          fill="none"
          strokeWidth="10"
          strokeLinecap="round"
        >
          <path d="M15 36V24Q15 15 24 15H36" />
          <path d="M64 15H76Q85 15 85 24V36" />
          <path d="M85 64V76Q85 85 76 85H64" />
          <path d="M36 85H24Q15 85 15 76V64" />
        </g>
        <circle className={styles.dot} cx="50" cy="50" r="11" />
      </svg>
      {hasExclamation ? '잡았다!' : '잡았다'}
    </span>
  )
}
