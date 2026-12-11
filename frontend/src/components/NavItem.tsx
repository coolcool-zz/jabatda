import type { ReactNode } from 'react'
import styles from './NavItem.module.css'

type NavItemProps = {
  href: string
  isActive?: boolean
  children: ReactNode
}

export function NavItem({ href, isActive = false, children }: NavItemProps) {
  return (
    <a
      href={href}
      className={isActive ? `${styles.item} ${styles.active}` : styles.item}
      aria-current={isActive ? 'true' : undefined}
    >
      {children}
    </a>
  )
}
