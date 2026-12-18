import { useEffect, useId, useRef, useState } from 'react'
import type { KeyboardEvent } from 'react'
import { useNavigate } from '@tanstack/react-router'
import { useTenants } from '../hooks/useTenants'
import styles from './TenantSwitcher.module.css'

type TenantSwitcherProps = {
  /** 지금 보고 있는 조직. 고르지 않았으면 `undefined`. */
  tenantId: string | undefined
}

/**
 * 전체 관리자가 볼 조직을 바꾸는 버튼. 메뉴에서 조직의 묶음 바로 위에 둔다.
 * 누르면 조직 목록이 펼쳐지고, 고르면 그 조직의 예약 현황으로 간다.
 */
export function TenantSwitcher({ tenantId }: TenantSwitcherProps) {
  const listId = useId()
  const tenants = useTenants()
  const navigate = useNavigate()
  const [isOpen, setIsOpen] = useState(false)
  const rootRef = useRef<HTMLDivElement>(null)
  const buttonRef = useRef<HTMLButtonElement>(null)

  // 펼쳐져 있는 동안 바깥을 누르면 닫는다.
  useEffect(() => {
    if (!isOpen) {
      return
    }
    function handlePointerDown(event: PointerEvent) {
      if (event.target instanceof Node && !rootRef.current?.contains(event.target)) {
        setIsOpen(false)
      }
    }
    document.addEventListener('pointerdown', handlePointerDown)
    return () => document.removeEventListener('pointerdown', handlePointerDown)
  }, [isOpen])

  const current =
    tenants.status === 'success'
      ? tenants.data.find((tenant) => tenant.id === tenantId)
      : undefined

  function handleKeyDown(event: KeyboardEvent<HTMLDivElement>) {
    if (event.key === 'Escape' && isOpen) {
      setIsOpen(false)
      buttonRef.current?.focus()
    }
  }

  function handleSelect(selectedId: string) {
    setIsOpen(false)
    void navigate({ to: '/tenants/$tenantId/reservations', params: { tenantId: selectedId } })
  }

  function handleClear() {
    setIsOpen(false)
    void navigate({ to: '/admin' })
  }

  function renderOptions() {
    if (tenants.status === 'loading') {
      return <p className={styles.message}>불러오는 중…</p>
    }
    if (tenants.status === 'error') {
      return <p className={styles.message}>조직을 불러오지 못했습니다.</p>
    }
    if (tenants.data.length === 0) {
      return <p className={styles.message}>조직이 없습니다.</p>
    }
    return (
      <>
        {tenants.data.map((tenant) => (
          <li key={tenant.id}>
            <button
              type="button"
              className={styles.option}
              aria-current={tenant.id === tenantId ? 'true' : undefined}
              onClick={() => handleSelect(tenant.id)}
            >
              <span className={styles.optionName}>{tenant.name}</span>
              {tenant.id === tenantId ? <span aria-hidden="true">✓</span> : null}
            </button>
          </li>
        ))}
        {tenantId === undefined ? null : (
          <li>
            <div className={styles.divider} />
            <button
              type="button"
              className={`${styles.option} ${styles.clear}`}
              onClick={handleClear}
            >
              조직 선택 안 함
            </button>
          </li>
        )}
      </>
    )
  }

  return (
    <div ref={rootRef} onKeyDown={handleKeyDown}>
      <div className={styles.anchor}>
        <button
          ref={buttonRef}
          type="button"
          className={styles.button}
          aria-expanded={isOpen}
          aria-controls={listId}
          onClick={() => setIsOpen((current) => !current)}
        >
          <span className={styles.text}>
            <span className={styles.caption}>조직</span>
            <span className={current ? styles.name : `${styles.name} ${styles.placeholder}`}>
              {current?.name ?? tenantId ?? '조직 선택'}
            </span>
          </span>
          <span className={styles.chevron} aria-hidden="true">
            {isOpen ? '▴' : '▾'}
          </span>
        </button>
        {isOpen ? (
          <ul className={styles.list} id={listId}>
            {renderOptions()}
          </ul>
        ) : null}
      </div>
      {/* 안내는 버튼에 딸린 말이므로 메뉴가 아니라 버튼 바로 아래에 붙인다. */}
      {tenantId === undefined ? (
        <p className={styles.hint}>조직을 고르면 그 조직의 예약과 관리 메뉴가 나타납니다.</p>
      ) : null}
    </div>
  )
}
