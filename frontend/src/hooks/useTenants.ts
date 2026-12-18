import { useSyncExternalStore } from 'react'
import type { AsyncState } from '../lib/asyncState'
import type { Tenant } from '../lib/session'
import { fetchTenants, subscribeTenants, tenantsVersion } from '../lib/tenants'
import { useAsyncData } from './useAsyncData'

/** 볼 수 있는 조직 목록을 불러온다. 조직이 만들어지거나 지워지면 다시 불러온다. */
export function useTenants(): AsyncState<Tenant[]> {
  const version = useSyncExternalStore(subscribeTenants, tenantsVersion)
  return useAsyncData(`tenants-${version}`, fetchTenants).state
}
