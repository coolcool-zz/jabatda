import { Link } from '@tanstack/react-router'
import type { Session } from '../lib/session'
import { TenantSwitcher } from './TenantSwitcher'
import styles from './SideMenu.module.css'

type SideMenuProps = {
  session: Session
  /** 지금 보고 있는 조직. 전체 관리자가 조직을 고르지 않았으면 `undefined`. */
  tenantId: string | undefined
}

/** 왼쪽 메뉴. 역할에 따라 쓸 수 있는 화면만, 묶음으로 나눠 보여 준다. */
export function SideMenu({ session, tenantId }: SideMenuProps) {
  const isSystemAdmin = session.role === 'SYSTEM_ADMIN'
  const canManage = session.role !== 'MEMBER'

  return (
    <>
      {/*
        메뉴는 묶음 제목 아래에 화면을 둔다. 조직의 화면은 "예약"과 "관리" 두 묶음이다.
        전체 관리자에게는 조직과 무관한 "전체 관리" 묶음이 맨 위에 있고, 그 아래에 조직 전환
        버튼과 고른 조직의 묶음이 온다. 조직을 고르거나 바꿔도 "전체 관리"의 자리가 움직이지
        않게 하고, 전환 버튼을 그것이 바꾸는 메뉴 바로 위에 두기 위해서다.
      */}
      {isSystemAdmin ? (
        <section className={styles.group} aria-labelledby="side-menu-system">
          <h2 className={styles.heading} id="side-menu-system">
            전체 관리
          </h2>
          <div className={styles.items}>
            <Link className={styles.link} to="/admin/tenants">
              조직 관리
            </Link>
            <Link className={styles.link} to="/admin/admins">
              전체 관리자 계정
            </Link>
          </div>
        </section>
      ) : null}
      {isSystemAdmin ? (
        <div className={styles.tenantArea}>
          <TenantSwitcher tenantId={tenantId} />
        </div>
      ) : null}
      {tenantId !== undefined ? (
        <section className={styles.group} aria-labelledby="side-menu-reservations">
          <h2 className={styles.heading} id="side-menu-reservations">
            예약
          </h2>
          <div className={styles.items}>
            <Link
              className={styles.link}
              to="/tenants/$tenantId/reservations"
              params={{ tenantId }}
            >
              예약 현황
            </Link>
            {isSystemAdmin ? null : (
              <Link
                className={styles.link}
                to="/tenants/$tenantId/my-reservations"
                params={{ tenantId }}
              >
                내 예약
              </Link>
            )}
          </div>
        </section>
      ) : null}
      {tenantId !== undefined && canManage ? (
        <section className={styles.group} aria-labelledby="side-menu-management">
          <h2 className={styles.heading} id="side-menu-management">
            관리
          </h2>
          <div className={styles.items}>
            <Link className={styles.link} to="/tenants/$tenantId/resources" params={{ tenantId }}>
              자원 관리
            </Link>
            <Link className={styles.link} to="/tenants/$tenantId/members" params={{ tenantId }}>
              구성원 관리
            </Link>
            <Link className={styles.link} to="/tenants/$tenantId/settings" params={{ tenantId }}>
              조직 설정
            </Link>
          </div>
        </section>
      ) : null}
    </>
  )
}
