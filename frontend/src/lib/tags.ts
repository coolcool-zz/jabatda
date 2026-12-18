/** 태그. 자원용과 구성원용이 따로 있고, 자원 관리와 구성원 관리 화면이 함께 쓴다. */
import { apiDelete, apiGet, apiPost, apiPut } from './apiClient'

export type Tag = {
  id: number
  name: string
}

export type TagTarget = 'RESOURCE' | 'MEMBER'

export const TAG_NAME_MAX_LENGTH = 30

const tagsPath = (tenantId: string) => `/api/tenants/${encodeURIComponent(tenantId)}/tags`

export function fetchTags(tenantId: string, target: TagTarget): Promise<Tag[]> {
  return apiGet<Tag[]>(`${tagsPath(tenantId)}?target=${target}`)
}

export function createTag(tenantId: string, target: TagTarget, name: string): Promise<Tag> {
  return apiPost<Tag>(tagsPath(tenantId), { target, name })
}

export function renameTag(tenantId: string, tagId: number, name: string): Promise<Tag> {
  return apiPut<Tag>(`${tagsPath(tenantId)}/${tagId}`, { name })
}

export function deleteTag(tenantId: string, tagId: number): Promise<void> {
  return apiDelete(`${tagsPath(tenantId)}/${tagId}`)
}
