import { useState } from 'react'
import type { FormEvent } from 'react'
import { getRouteApi, useRouter } from '@tanstack/react-router'
import { Button } from '../../../components/Button'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import { forgetSession } from '../../../lib/session'
import { notifyTenantsChanged } from '../../../lib/tenants'
import { renameTenant } from '../api'
import styles from './TenantSettingsPage.module.css'

const tenantRoute = getRouteApi('/app/tenants/$tenantId')

type FormState =
  | { status: 'idle' }
  | { status: 'submitting' }
  | { status: 'done' }
  | { status: 'error'; message: string }

/** O-3 조직 설정. 조직명만 바꿀 수 있다. 조직 ID와 시간대는 바꿀 수 없다. */
export function TenantSettingsPage() {
  const { tenant } = tenantRoute.useRouteContext()
  const router = useRouter()
  const [name, setName] = useState(tenant.name)
  const [form, setForm] = useState<FormState>({ status: 'idle' })

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setForm({ status: 'submitting' })
    try {
      await renameTenant(tenant.id, name)
      // 메뉴와 다른 화면에 보이는 조직명도 새 이름으로 바뀌게 한다.
      forgetSession()
      notifyTenantsChanged()
      await router.invalidate()
      setForm({ status: 'done' })
    } catch (error) {
      setForm({ status: 'error', message: errorMessage(error) })
    }
  }

  return (
    <div className={styles.page}>
      <PageHeader title="조직 설정" />
      <Panel>
        <dl className={styles.info}>
          <dt>조직 ID</dt>
          <dd>{tenant.id} (바꿀 수 없음)</dd>
          <dt>시간대</dt>
          <dd>{tenant.timezone} (바꿀 수 없음)</dd>
        </dl>
        <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
          <TextField
            label="조직명 (50자까지, 다른 조직과 겹쳐도 됩니다)"
            value={name}
            onChange={(event) => setName(event.target.value)}
            maxLength={50}
            required
          />
          {form.status === 'error' ? (
            <ErrorAlert title="조직명을 바꾸지 못했습니다">{form.message}</ErrorAlert>
          ) : null}
          {form.status === 'done' ? (
            <p className={styles.done} role="status">
              조직명을 바꿨습니다.
            </p>
          ) : null}
          <div className={formStyles.actions}>
            <Button type="submit" disabled={form.status === 'submitting'}>
              {form.status === 'submitting' ? '저장하는 중…' : '저장'}
            </Button>
          </div>
        </form>
      </Panel>
    </div>
  )
}
