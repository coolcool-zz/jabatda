import { useState } from 'react'
import { getRouteApi } from '@tanstack/react-router'
import { AsyncContent } from '../../../components/AsyncContent'
import { Button } from '../../../components/Button'
import { ConfirmDialog } from '../../../components/ConfirmDialog'
import { EmptyMessage } from '../../../components/EmptyMessage'
import { ErrorAlert } from '../../../components/ErrorAlert'
import { PageHeader } from '../../../components/PageHeader'
import { Panel } from '../../../components/Panel'
import { TagFilter } from '../../../components/TagFilter'
import { TagManagerDialog } from '../../../components/TagManagerDialog'
import { useAsyncData } from '../../../hooks/useAsyncData'
import { errorMessage } from '../../../lib/apiClient'
import { ruleOn } from '../../../lib/reservationSlots'
import { fetchTags } from '../../../lib/tags'
import { DAY_MS, dateKey, todayIn } from '../../../lib/zonedTime'
import {
  countReservations,
  deleteResource,
  fetchAllResources,
  reorderResources,
  setResourceActive,
} from '../api'
import { ruleText } from '../ruleText'
import type { ManagedResource } from '../types'
import { ResourceFormDialog } from './ResourceFormDialog'
import { ResourceItem } from './ResourceItem'
import listStyles from './ResourceList.module.css'
import styles from './ResourcesPage.module.css'

const tenantRoute = getRouteApi('/app/tenants/$tenantId')

type OpenDialog =
  | { kind: 'create' }
  | { kind: 'edit'; resource: ManagedResource }
  | { kind: 'deactivate'; resource: ManagedResource; reservationCount: number }
  | { kind: 'delete'; resource: ManagedResource; reservationCount: number }
  | { kind: 'tags' }
  | null

/** O-1 자원 관리. 자원을 등록·수정·삭제하고, 순서를 바꾸고, 자원용 태그를 관리한다. */
export function ResourcesPage() {
  const { tenant } = tenantRoute.useRouteContext()
  const data = useAsyncData(tenant.id, () =>
    Promise.all([fetchAllResources(tenant.id), fetchTags(tenant.id, 'RESOURCE')]),
  )
  const [today] = useState(() => todayIn(tenant.timezone, Date.now()))
  const [selectedTagIds, setSelectedTagIds] = useState<number[]>([])
  const [dialog, setDialog] = useState<OpenDialog>(null)
  const [draggingId, setDraggingId] = useState<number | null>(null)
  const [dropTargetId, setDropTargetId] = useState<number | null>(null)
  const [isBusy, setIsBusy] = useState(false)
  const [error, setError] = useState('')

  async function run(action: () => Promise<unknown>) {
    setIsBusy(true)
    setError('')
    try {
      await action()
      data.reload()
    } catch (caught) {
      setError(errorMessage(caught))
    } finally {
      setIsBusy(false)
    }
  }

  function handleSaved() {
    setDialog(null)
    data.reload()
  }

  /** `movedId`를 `targetId`의 자리로 옮긴 순서를 서버에 보낸다. */
  function handleReorder(resources: ManagedResource[], movedId: number, targetId: number) {
    const ids = resources.map((resource) => resource.id)
    const from = ids.indexOf(movedId)
    const to = ids.indexOf(targetId)
    if (from === -1 || to === -1 || from === to) {
      return
    }
    ids.splice(to, 0, ...ids.splice(from, 1))
    void run(() => reorderResources(tenant.id, ids))
  }

  /** 비활성으로 바꾸거나 삭제하기 전에, 사라질 예약의 수를 먼저 물어 확인 창을 연다. */
  function handleAskRemoval(kind: 'deactivate' | 'delete', resource: ManagedResource) {
    void run(async () => {
      const reservationCount = await countReservations(tenant.id, resource.id)
      setDialog({ kind, resource, reservationCount })
    })
  }

  function nextRuleText(resource: ManagedResource): string | null {
    const { nextRule, nextRuleFrom } = resource
    if (!nextRule || !nextRuleFrom || nextRuleFrom <= dateKey(today)) {
      return null
    }
    const when = nextRuleFrom === dateKey(today + DAY_MS) ? '내일' : nextRuleFrom
    return `${when}부터 ${ruleText(nextRule)}`
  }

  return (
    <div className={styles.page}>
      <PageHeader
        title="자원 관리"
        description={`${tenant.name} · 예약 설정은 오늘 적용되는 값입니다.`}
        actions={
          <>
            <Button variant="secondary" onClick={() => setDialog({ kind: 'tags' })}>
              태그 관리
            </Button>
            <Button onClick={() => setDialog({ kind: 'create' })}>자원 등록</Button>
          </>
        }
      />
      {error ? <ErrorAlert title="처리하지 못했습니다">{error}</ErrorAlert> : null}
      <AsyncContent
        state={data.state}
        errorTitle="자원을 불러오지 못했습니다"
        onRetry={data.reload}
      >
        {([resources, tags]) => {
          const isFiltering = selectedTagIds.length > 0
          const shown = isFiltering
            ? resources.filter((resource) =>
                resource.tagIds.some((tagId) => selectedTagIds.includes(tagId)),
              )
            : resources
          return (
            <>
              {tags.length > 0 ? (
                <TagFilter
                  tags={tags}
                  selectedTagIds={selectedTagIds}
                  onToggle={(tagId) =>
                    setSelectedTagIds((current) =>
                      current.includes(tagId)
                        ? current.filter((id) => id !== tagId)
                        : [...current, tagId],
                    )
                  }
                />
              ) : null}
              <Panel>
                {resources.length === 0 ? (
                  <EmptyMessage>등록한 자원이 없습니다. 자원을 등록해 주세요.</EmptyMessage>
                ) : shown.length === 0 ? (
                  <EmptyMessage>고른 태그가 붙은 자원이 없습니다.</EmptyMessage>
                ) : (
                  <ul className={listStyles.list}>
                    {shown.map((resource, index) => (
                      <ResourceItem
                        key={resource.id}
                        resource={resource}
                        todayRule={ruleOn(resource, today)}
                        nextRuleText={nextRuleText(resource)}
                        tags={tags}
                        canReorder={!isFiltering}
                        isFirst={index === 0}
                        isLast={index === shown.length - 1}
                        isDragging={draggingId === resource.id}
                        isDropTarget={
                          draggingId !== null &&
                          draggingId !== resource.id &&
                          dropTargetId === resource.id
                        }
                        isBusy={isBusy}
                        onMove={(direction) => {
                          const neighbor = shown[index + direction]
                          if (neighbor) {
                            handleReorder(resources, resource.id, neighbor.id)
                          }
                        }}
                        onDragStart={() => setDraggingId(resource.id)}
                        onDragEnter={() => setDropTargetId(resource.id)}
                        onDragEnd={() => {
                          setDraggingId(null)
                          setDropTargetId(null)
                        }}
                        onDrop={() => {
                          if (draggingId !== null) {
                            handleReorder(resources, draggingId, resource.id)
                          }
                          setDraggingId(null)
                          setDropTargetId(null)
                        }}
                        onEdit={() => setDialog({ kind: 'edit', resource })}
                        onToggleActive={() =>
                          resource.isActive
                            ? handleAskRemoval('deactivate', resource)
                            : void run(() => setResourceActive(tenant.id, resource.id, true))
                        }
                        onDelete={() => handleAskRemoval('delete', resource)}
                      />
                    ))}
                  </ul>
                )}
              </Panel>
              <p className={styles.note}>
                {isFiltering
                  ? '태그로 걸러 보는 중에는 순서를 바꿀 수 없습니다.'
                  : '줄을 끌거나 ↑ ↓ 버튼으로 순서를 바꿉니다. 이 순서가 예약 현황의 자원 줄 순서가 됩니다.'}
              </p>
              {dialog?.kind === 'create' || dialog?.kind === 'edit' ? (
                <ResourceFormDialog
                  tenantId={tenant.id}
                  resource={dialog.kind === 'edit' ? dialog.resource : null}
                  todayRule={dialog.kind === 'edit' ? ruleOn(dialog.resource, today) : null}
                  tags={tags}
                  onClose={() => setDialog(null)}
                  onSaved={handleSaved}
                />
              ) : null}
              {dialog?.kind === 'tags' ? (
                <TagManagerDialog
                  tenantId={tenant.id}
                  target="RESOURCE"
                  tags={tags}
                  onChanged={data.reload}
                  onClose={() => setDialog(null)}
                />
              ) : null}
            </>
          )
        }}
      </AsyncContent>
      {dialog?.kind === 'deactivate' ? (
        <ConfirmDialog
          title="비활성 전환 확인"
          confirmLabel="비활성으로 바꾸기"
          onConfirm={async () => {
            await setResourceActive(tenant.id, dialog.resource.id, false)
            handleSaved()
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.resource.name}을(를) 비활성으로 바꾸면 예약할 수 없게 되고, 이 자원에 잡혀 있던{' '}
            <strong>예약 {dialog.reservationCount}건이 사라집니다.</strong> 다시 활성으로 바꿔도
            사라진 예약은 돌아오지 않습니다.
          </p>
        </ConfirmDialog>
      ) : null}
      {dialog?.kind === 'delete' ? (
        <ConfirmDialog
          title="자원 삭제 확인"
          confirmLabel="삭제"
          onConfirm={async () => {
            await deleteResource(tenant.id, dialog.resource.id)
            handleSaved()
          }}
          onClose={() => setDialog(null)}
        >
          <p>
            {dialog.resource.name}을(를) 삭제하면 이 자원에 잡혀 있던{' '}
            <strong>예약 {dialog.reservationCount}건이 사라집니다.</strong> 되돌릴 수 없습니다.
          </p>
        </ConfirmDialog>
      ) : null}
    </div>
  )
}
