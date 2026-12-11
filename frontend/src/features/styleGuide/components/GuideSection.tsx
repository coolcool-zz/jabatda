import type { ReactNode } from 'react'
import styles from './GuideSection.module.css'

type GuideSectionProps = {
  id: string
  title: string
  description?: string
  children: ReactNode
}

export function GuideSection({
  id,
  title,
  description,
  children,
}: GuideSectionProps) {
  return (
    <section id={id} className={styles.section}>
      <h2>{title}</h2>
      {description ? <p className={styles.description}>{description}</p> : null}
      <div className={styles.body}>{children}</div>
    </section>
  )
}
