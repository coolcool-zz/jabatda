/** 태그. 자원용과 구성원용이 따로 있고, 자원 관리와 구성원 관리 화면이 함께 쓴다. */
import { apiDelete, apiGet, apiPost, apiPut } from './apiClient'

/** 태그의 색. 서버에는 이름만 저장되고, 실제 색 값은 디자인 토큰에 있다. */
export type TagColor = 'GRAY' | 'RED' | 'YELLOW' | 'GREEN' | 'BLUE'

export type Tag = {
  id: number
  name: string
  color: TagColor
}

/** 색을 고르지 않았을 때의 색. */
export const DEFAULT_TAG_COLOR: TagColor = 'GRAY'

/** 고를 수 있는 색. 화면에 보여 주는 순서다. */
export const TAG_COLORS: { color: TagColor; label: string }[] = [
  { color: 'GRAY', label: '회색' },
  { color: 'RED', label: '붉은색' },
  { color: 'YELLOW', label: '노란색' },
  { color: 'GREEN', label: '초록색' },
  { color: 'BLUE', label: '푸른색' },
]

export type TagTarget = 'RESOURCE' | 'MEMBER'

export const TAG_NAME_MAX_LENGTH = 30

const tagsPath = (tenantId: string) => `/api/tenants/${encodeURIComponent(tenantId)}/tags`

export function fetchTags(tenantId: string, target: TagTarget): Promise<Tag[]> {
  return apiGet<Tag[]>(`${tagsPath(tenantId)}?target=${target}`)
}

export function createTag(
  tenantId: string,
  target: TagTarget,
  name: string,
  color: TagColor,
): Promise<Tag> {
  return apiPost<Tag>(tagsPath(tenantId), { target, name, color })
}

/** 이름과 색을 바꾼다. */
export function updateTag(
  tenantId: string,
  tagId: number,
  name: string,
  color: TagColor,
): Promise<Tag> {
  return apiPut<Tag>(`${tagsPath(tenantId)}/${tagId}`, { name, color })
}

export function deleteTag(tenantId: string, tagId: number): Promise<void> {
  return apiDelete(`${tagsPath(tenantId)}/${tagId}`)
}
