/*
 * 화면 주소와 화면을 잇는다. 주소 목록과 이동 규칙은 화면 목록 문서의 "화면 주소" 절을 따른다.
 *
 * 다른 주소로 보내는 경우는 네 가지뿐이다.
 *   1. `/` → 역할의 첫 화면
 *   2. 로그인하지 않았다 → `/login` (초대 링크는 예외)
 *   3. 임시 비밀번호 상태다 → `/new-password` (어느 주소에서든. 이 규칙이 가장 먼저다)
 *   4. 이미 로그인했는데 `/login`에 왔다(또는 필요 없는데 `/new-password`에 왔다) → 역할의 첫 화면
 * 그 밖에 없는 주소나 권한이 없는 화면은 주소를 바꾸지 않고 그 자리에 안내를 보여 준다.
 */
import {
  Outlet,
  createRootRoute,
  createRoute,
  createRouter,
  notFound,
  redirect,
} from '@tanstack/react-router'
import { AppShell } from './components/AppShell'
import { NotFoundPage } from './components/NotFoundPage'
import { AccountPage } from './features/account/components/AccountPage'
import { LoginPage } from './features/auth/components/LoginPage'
import { NewPasswordPage } from './features/auth/components/NewPasswordPage'
import { MembersPage } from './features/members/components/MembersPage'
import { MyReservationsPage } from './features/myReservations/components/MyReservationsPage'
import { ReservationBoardPage } from './features/reservations/components/ReservationBoardPage'
import { ResourcesPage } from './features/resources/components/ResourcesPage'
import { SignupPage } from './features/signup/components/SignupPage'
import { StyleGuidePage } from './features/styleGuide/components/StyleGuidePage'
import { ApiError } from './lib/apiClient'
import { loadSession } from './lib/session'
import type { Session, Tenant } from './lib/session'
import { SystemAdminsPage } from './features/systemAdmins/components/SystemAdminsPage'
import { TenantAdminPage } from './features/tenantAdmin/components/TenantAdminPage'
import { TenantSettingsPage } from './features/tenantSettings/components/TenantSettingsPage'
import { fetchTenant } from './lib/tenants'

/** 역할의 첫 화면으로 보낸다. 구성원은 자기 조직의 예약 현황, 전체 관리자는 `/admin`. */
function redirectHome(session: Session | null): never {
  if (!session) {
    throw redirect({ to: '/login' })
  }
  if (session.tenant) {
    throw redirect({
      to: '/tenants/$tenantId/reservations',
      params: { tenantId: session.tenant.id },
    })
  }
  throw redirect({ to: '/admin' })
}

function isOpenToGuests(pathname: string): boolean {
  return (
    pathname === '/login' || pathname.startsWith('/invite/') || pathname === '/style-guide'
  )
}

const rootRoute = createRootRoute({
  // 없는 주소에서도 실행되므로, 로그인과 임시 비밀번호에 따른 이동을 여기서 한꺼번에 처리한다.
  beforeLoad: async ({ location }) => {
    const session = await loadSession()
    if (session?.mustChangePassword && location.pathname !== '/new-password') {
      throw redirect({ to: '/new-password' })
    }
    if (!session && !isOpenToGuests(location.pathname)) {
      throw redirect({ to: '/login' })
    }
    return { session }
  },
  component: Outlet,
  notFoundComponent: NotFoundPage,
})

const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  beforeLoad: ({ context }) => redirectHome(context.session),
})

const loginRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: 'login',
  beforeLoad: ({ context }) => {
    if (context.session) {
      redirectHome(context.session)
    }
  },
  component: LoginPage,
})

const newPasswordRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: 'new-password',
  beforeLoad: ({ context }) => {
    if (!context.session?.mustChangePassword) {
      redirectHome(context.session)
    }
  },
  component: NewPasswordPage,
})

const inviteRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: 'invite/$code',
  component: SignupPage,
})

const styleGuideRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: 'style-guide',
  component: StyleGuidePage,
})

/** 로그인한 사람만 쓰는 화면들의 틀. 주소에는 나타나지 않는다. */
const appRoute = createRoute({
  getParentRoute: () => rootRoute,
  id: 'app',
  beforeLoad: ({ context }) => {
    if (!context.session) {
      throw redirect({ to: '/login' })
    }
    return { session: context.session }
  },
  component: AppShell,
})

const accountRoute = createRoute({
  getParentRoute: () => appRoute,
  path: 'account',
  component: AccountPage,
})

const adminRoute = createRoute({
  getParentRoute: () => appRoute,
  path: 'admin',
  beforeLoad: ({ context }) => {
    if (context.session.role !== 'SYSTEM_ADMIN') {
      throw notFound()
    }
  },
})

/** 전체 관리자의 첫 화면. 왼쪽 메뉴만 있고 내용은 비어 있다. */
const adminHomeRoute = createRoute({
  getParentRoute: () => adminRoute,
  path: '/',
})

const adminTenantsRoute = createRoute({
  getParentRoute: () => adminRoute,
  path: 'tenants',
  component: TenantAdminPage,
})

const adminAdminsRoute = createRoute({
  getParentRoute: () => adminRoute,
  path: 'admins',
  component: SystemAdminsPage,
})

async function loadTenant(session: Session, tenantId: string): Promise<Tenant> {
  if (session.tenant) {
    // 구성원은 자기 조직만 볼 수 있다.
    if (session.tenant.id !== tenantId) {
      throw notFound()
    }
    return session.tenant
  }
  try {
    return await fetchTenant(tenantId)
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) {
      throw notFound()
    }
    throw error
  }
}

const tenantRoute = createRoute({
  getParentRoute: () => appRoute,
  path: 'tenants/$tenantId',
  beforeLoad: async ({ context, params }) => ({
    tenant: await loadTenant(context.session, params.tenantId),
  }),
})

const tenantIndexRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: '/',
  beforeLoad: () => {
    throw notFound()
  },
})

const reservationsRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: 'reservations',
  component: ReservationBoardPage,
})

const myReservationsRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: 'my-reservations',
  beforeLoad: ({ context }) => {
    // 전체 관리자는 예약을 하지 않으므로 내 예약이 없다.
    if (context.session.role === 'SYSTEM_ADMIN') {
      throw notFound()
    }
  },
  component: MyReservationsPage,
})

function requireManager({ context }: { context: { session: Session } }): void {
  if (context.session.role === 'MEMBER') {
    throw notFound()
  }
}

const resourcesRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: 'resources',
  beforeLoad: requireManager,
  component: ResourcesPage,
})

const membersRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: 'members',
  beforeLoad: requireManager,
  component: MembersPage,
})

const settingsRoute = createRoute({
  getParentRoute: () => tenantRoute,
  path: 'settings',
  beforeLoad: requireManager,
  component: TenantSettingsPage,
})

const routeTree = rootRoute.addChildren([
  indexRoute,
  loginRoute,
  newPasswordRoute,
  inviteRoute,
  styleGuideRoute,
  appRoute.addChildren([
    accountRoute,
    adminRoute.addChildren([adminHomeRoute, adminTenantsRoute, adminAdminsRoute]),
    tenantRoute.addChildren([
      tenantIndexRoute,
      reservationsRoute,
      myReservationsRoute,
      resourcesRoute,
      membersRoute,
      settingsRoute,
    ]),
  ]),
])

export const router = createRouter({
  routeTree,
  defaultNotFoundComponent: NotFoundPage,
})

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router
  }
}
