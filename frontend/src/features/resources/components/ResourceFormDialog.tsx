import { useState } from 'react'
import type { FormEvent } from 'react'
import { Button } from '../../../components/Button'
import { Dialog } from '../../../components/Dialog'
import { ErrorAlert } from '../../../components/ErrorAlert'
import formStyles from '../../../components/Form.module.css'
import { SelectField } from '../../../components/SelectField'
import { TextAreaField } from '../../../components/TextAreaField'
import { TextField } from '../../../components/TextField'
import { errorMessage } from '../../../lib/apiClient'
import type { ReservationRule } from '../../../lib/reservationSlots'
import type { SubmitState } from '../../../lib/submitState'
import { TagChip } from '../../../components/TagChip'
import type { Tag } from '../../../lib/tags'
import { countLostByRuleChange, createResource, updateResource } from '../api'
import { MINUTES_PER_DAY, clockMinutes, clockText, ruleText } from '../ruleText'
import type { ManagedResource } from '../types'

const TEN_MINUTE_STEPS = Array.from({ length: MINUTES_PER_DAY / 10 }, (_, index) => index * 10)
const DEFAULT_RULE: ReservationRule = { unitMinutes: 30, opensAt: '00:00', closesAt: '00:00' }

type ResourceFormDialogProps = {
  tenantId: string
  /** 수정할 자원. 새로 등록할 때는 `null`. */
  resource: ManagedResource | null
  /** 오늘 적용되는 예약 설정. 수정할 때 참고로 보여 준다. */
  todayRule: ReservationRule | null
  tags: Tag[]
  onClose: () => void
  onSaved: () => void
}

/**
 * 자원 등록 / 수정 대화 상자.
 * 예약 설정이 맞는지는 입력을 돕기 위해 화면에서도 확인하지만, 백엔드도 같은 검사를 한다.
 */
export function ResourceFormDialog({
  tenantId,
  resource,
  todayRule,
  tags,
  onClose,
  onSaved,
}: ResourceFormDialogProps) {
  // 내일부터 바뀌기로 되어 있으면 바뀔 설정을 채운 채로 연다. 마지막으로 정한 값을 이어서 고치게 하려는 것이다.
  const initialRule = resource?.nextRule ?? todayRule ?? DEFAULT_RULE
  const [name, setName] = useState(resource?.name ?? '')
  const [description, setDescription] = useState(resource?.description ?? '')
  const [tagIds, setTagIds] = useState(resource?.tagIds ?? [])
  const [unitText, setUnitText] = useState(String(initialRule.unitMinutes))
  const [opens, setOpens] = useState(clockMinutes(initialRule.opensAt))
  // 끝은 24:00(1440)까지 고를 수 있다. 저장할 때 24:00은 00:00으로 적는다.
  const [closes, setCloses] = useState(clockMinutes(initialRule.closesAt) || MINUTES_PER_DAY)
  /** 예약 설정을 바꿀 때, 사라질 예약의 수를 보여 주고 확인을 받는 단계. */
  const [lostCount, setLostCount] = useState<number | null>(null)
  const [submit, setSubmit] = useState<SubmitState>({ status: 'idle' })

  const unitMinutes = Number(unitText)
  const isUnitValid =
    Number.isInteger(unitMinutes) &&
    unitMinutes >= 10 &&
    unitMinutes <= MINUTES_PER_DAY &&
    unitMinutes % 10 === 0
  const windowMinutes = closes > opens ? closes - opens : closes - opens + MINUTES_PER_DAY
  const isDivisible = isUnitValid && windowMinutes % unitMinutes === 0
  const rule: ReservationRule = {
    unitMinutes,
    opensAt: clockText(opens),
    closesAt: clockText(closes % MINUTES_PER_DAY),
  }
  const isRuleChanged =
    resource !== null &&
    (rule.unitMinutes !== initialRule.unitMinutes ||
      rule.opensAt !== initialRule.opensAt ||
      rule.closesAt !== initialRule.closesAt)

  function ruleCheckText(): string {
    if (!isUnitValid) {
      return '예약 단위 시간은 10분 이상 1440분(하루) 이하이고 10분으로 나누어떨어져야 합니다.'
    }
    const overnight = closes <= opens ? ' (다음 날까지)' : ''
    if (!isDivisible) {
      return `예약 가능 시간이 ${windowMinutes}분${overnight}이라 ${unitMinutes}분 단위로 나누어떨어지지 않습니다.`
    }
    return `예약 가능 시간 ${windowMinutes}분${overnight} = ${windowMinutes / unitMinutes}칸`
  }

  function handleToggleTag(tagId: number) {
    setTagIds((current) =>
      current.includes(tagId) ? current.filter((id) => id !== tagId) : [...current, tagId],
    )
  }

  async function save() {
    const input = { name, description, tagIds, rule }
    if (resource) {
      await updateResource(tenantId, resource.id, input)
    } else {
      await createResource(tenantId, input)
    }
    onSaved()
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!isDivisible) {
      return
    }
    setSubmit({ status: 'submitting' })
    try {
      if (resource && isRuleChanged && lostCount === null) {
        setLostCount(await countLostByRuleChange(tenantId, resource.id, rule))
        setSubmit({ status: 'idle' })
        return
      }
      await save()
    } catch (error) {
      setSubmit({ status: 'error', message: errorMessage(error) })
    }
  }

  if (lostCount !== null) {
    return (
      <Dialog title="예약 설정 변경 확인" onClose={onClose}>
        <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
          <p className={formStyles.text}>
            새 설정({ruleText(rule)})은 내일의 예약부터 적용됩니다. 오늘까지의 예약에는 이전
            설정이 그대로 쓰입니다.
          </p>
          <p className={formStyles.text}>
            내일 이후의 예약 가운데 새 설정에 맞지 않는 <strong>예약 {lostCount}건이 사라집니다.</strong>{' '}
            설정을 다시 되돌려도 사라진 예약은 돌아오지 않습니다.
          </p>
          {submit.status === 'error' ? (
            <ErrorAlert title="저장하지 못했습니다">{submit.message}</ErrorAlert>
          ) : null}
          <div className={formStyles.actions}>
            <Button variant="secondary" onClick={() => setLostCount(null)}>
              돌아가기
            </Button>
            <Button type="submit" disabled={submit.status === 'submitting'}>
              {submit.status === 'submitting' ? '저장하는 중…' : '바꾸기'}
            </Button>
          </div>
        </form>
      </Dialog>
    )
  }

  return (
    <Dialog title={resource ? '자원 수정' : '자원 등록'} onClose={onClose}>
      <form className={formStyles.form} onSubmit={(event) => void handleSubmit(event)}>
        <TextField
          label="이름 (50자까지)"
          value={name}
          onChange={(event) => setName(event.target.value)}
          maxLength={50}
          required
        />
        <TextAreaField
          label="설명 (선택, 1000자까지)"
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          maxLength={1000}
          rows={2}
        />
        <TextField
          label="예약 단위 시간 (분)"
          type="number"
          value={unitText}
          onChange={(event) => setUnitText(event.target.value)}
          min={10}
          max={MINUTES_PER_DAY}
          step={10}
          required
        />
        <div className={formStyles.columns}>
          <SelectField
            label="예약 가능 시작 시각"
            value={opens}
            onChange={(event) => setOpens(Number(event.target.value))}
          >
            {TEN_MINUTE_STEPS.map((minutes) => (
              <option key={minutes} value={minutes}>
                {clockText(minutes)}
              </option>
            ))}
          </SelectField>
          <SelectField
            label="예약 가능 종료 시각"
            value={closes}
            onChange={(event) => setCloses(Number(event.target.value))}
          >
            {TEN_MINUTE_STEPS.map((minutes) => (
              <option key={minutes} value={minutes + 10}>
                {clockText(minutes + 10)}
              </option>
            ))}
          </SelectField>
        </div>
        <p className={formStyles.note} role="status">
          {ruleCheckText()}
          {closes <= opens && isDivisible
            ? ' 종료 시각이 시작 시각보다 이르거나 같으면 다음 날 그 시각까지로 봅니다.'
            : ''}
        </p>
        {resource?.nextRule && todayRule ? (
          <p className={formStyles.note}>
            오늘 적용되는 설정: {ruleText(todayRule)}. 위에는 {resource.nextRuleFrom}부터 바뀌기로
            되어 있는 설정이 채워져 있습니다.
          </p>
        ) : null}
        {tags.length > 0 ? (
          <fieldset className={formStyles.checks}>
            <legend>태그</legend>
            {tags.map((tag) => (
              <label key={tag.id} className={formStyles.check}>
                <input
                  type="checkbox"
                  checked={tagIds.includes(tag.id)}
                  onChange={() => handleToggleTag(tag.id)}
                />
                <TagChip tag={tag} />
              </label>
            ))}
          </fieldset>
        ) : null}
        {submit.status === 'error' ? (
          <ErrorAlert title="저장하지 못했습니다">{submit.message}</ErrorAlert>
        ) : null}
        <div className={formStyles.actions}>
          <Button variant="secondary" onClick={onClose}>
            닫기
          </Button>
          <Button type="submit" disabled={submit.status === 'submitting' || !isDivisible}>
            {submit.status === 'submitting' ? '저장하는 중…' : resource ? '저장' : '등록'}
          </Button>
        </div>
      </form>
    </Dialog>
  )
}
