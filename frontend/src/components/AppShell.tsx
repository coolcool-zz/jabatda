import { Outlet, getRouteApi, useParams } from '@tanstack/react-router'
import { AccountBox } from './AccountBox'
import { AppLayout } from './AppLayout'
import { SideMenu } from './SideMenu'

const appRoute = getRouteApi('/app')

/** 로그인한 뒤의 화면 틀. 왼쪽에 메뉴, 오른쪽에 화면 내용을 둔다. */
export function AppShell() {
  const { session } = appRoute.useRouteContext()
  const params = useParams({ strict: false })
  // 구성원은 늘 자기 조직을 본다. 전체 관리자는 주소에 있는 조직을 본다.
  const tenantId = session.tenant?.id ?? params.tenantId

  return (
    <AppLayout
      navigation={<SideMenu session={session} tenantId={tenantId} />}
      footer={<AccountBox session={session} />}
    >
      <Outlet />
    </AppLayout>
  )
}
