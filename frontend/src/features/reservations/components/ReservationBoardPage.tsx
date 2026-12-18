import { getRouteApi } from '@tanstack/react-router'
import { ReservationBoard } from './ReservationBoard'

const tenantRoute = getRouteApi('/app/tenants/$tenantId')

/** M-1 예약 현황. 주소에서 정해진 조직과 로그인한 사람을 받아 화면에 넘긴다. */
export function ReservationBoardPage() {
  const { tenant, session } = tenantRoute.useRouteContext()

  // 조직이 바뀌면 보던 날짜와 태그 선택을 처음으로 되돌린다.
  return (
    <ReservationBoard
      key={tenant.id}
      tenant={tenant}
      canReserve={session.role !== 'SYSTEM_ADMIN'}
    />
  )
}
