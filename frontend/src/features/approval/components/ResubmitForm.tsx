/*
 * 1230_백종민_반려된 결재를 고쳐서 다시 올리는 입력칸 추가
 */

import { useEffect, useState } from 'react'
import type { SubmitEvent } from 'react'
import type { ApprovalCondition, ApprovalDetail, Approver, ContractChangeType, MgmtFeeItem } from '../../../types/approval'
import type { ResubmitValues } from '../resubmit'
import { changeTypeLabels } from '../../../constants/status'
import { getApprovers, getMgmtFeeItems, resubmitApproval } from '../api'
import { hasDeposit, isMasterLease, mergeItems, toBody, toValues } from '../resubmit'

interface ResubmitFormProps {
  detail: ApprovalDetail
  condition: ApprovalCondition
  contractDeposit: number | null
  onResubmitted: (approvalId: number) => void
}

// 신규는 계약 등록에서만 올릴 수 있어서 고를 수 없다
const changeTypes: ContractChangeType[] = ['RENEWAL', 'CHANGE', 'CORRECTION']

export default function ResubmitForm({ detail, condition, contractDeposit, onResubmitted }: ResubmitFormProps) {
  const [values, setValues] = useState(() => toValues(detail, condition, contractDeposit))
  const [approvers, setApprovers] = useState<Approver[]>([])
  const [items, setItems] = useState<MgmtFeeItem[]>([])
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  useEffect(() => {
    let active = true

    Promise.all([getApprovers(), getMgmtFeeItems()])
      .then(([foundApprovers, foundItems]) => {
        if (!active) return
        setApprovers(foundApprovers)
        setItems(mergeItems(foundItems, condition))
      })
      .catch((error: Error) => { if (active) setMessage(error.message) })

    return () => { active = false }
  }, [condition])

  function change(next: Partial<ResubmitValues>) {
    setValues((current) => ({ ...current, ...next }))
  }

  // 올리는 동안 버튼을 막아 두 번 올라가지 않게 한다
  async function submit(event: SubmitEvent) {
    event.preventDefault()
    setBusy(true)
    setMessage('')
    try {
      onResubmitted(await resubmitApproval(detail.approvalId, toBody(detail, values)))
    } catch (error) {
      setMessage(error instanceof Error ? error.message : '요청을 처리하지 못했습니다.')
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit}>
      <h3>고쳐서 다시 올리기</h3>
      {!hasDeposit(detail) && <ChangeTypeField value={values.changeType} onChange={(changeType) => change({ changeType })} />}
      <DateField label="시작일" value={values.startDate} required onChange={(startDate) => change({ startDate })} />
      <DateField label="종료일" value={values.endDate} required onChange={(endDate) => change({ endDate })} />
      <MoneyField label={isMasterLease(detail) ? '월 지급액' : '임대료'} value={values.amount} required onChange={(amount) => change({ amount })} />
      {hasDeposit(detail) && <MoneyField label="보증금" value={values.deposit} required onChange={(deposit) => change({ deposit })} />}
      <DateField label="렌트프리 시작일 (없으면 비움)" value={values.rentFreeStart} onChange={(rentFreeStart) => change({ rentFreeStart })} />
      <DateField label="렌트프리 종료일 (없으면 비움)" value={values.rentFreeEnd} onChange={(rentFreeEnd) => change({ rentFreeEnd })} />
      {!isMasterLease(detail) && items.map((item) => (
        <MoneyField
          key={item.id}
          label={`${item.name} (없으면 비움)`}
          value={values.mgmtAmounts[item.id] ?? ''}
          onChange={(amount) => change({ mgmtAmounts: { ...values.mgmtAmounts, [item.id]: amount } })}
        />
      ))}
      <AssigneeField approvers={approvers} value={values.assigneeId} onChange={(assigneeId) => change({ assigneeId })} />
      <button type="submit" disabled={busy}>다시 올리기</button>
      {message && <p role="alert">{message}</p>}
    </form>
  )
}

interface FieldProps {
  label: string
  value: string
  required?: boolean
  onChange: (value: string) => void
}

function DateField({ label, value, required, onChange }: FieldProps) {
  return (
    <p>
      <label>{label} <input type="date" value={value} required={required} onChange={(event) => onChange(event.target.value)} /></label>
    </p>
  )
}

function MoneyField({ label, value, required, onChange }: FieldProps) {
  return (
    <p>
      <label>{label} <input type="number" min={0} value={value} required={required} onChange={(event) => onChange(event.target.value)} /> 원</label>
    </p>
  )
}

function ChangeTypeField({ value, onChange }: { value: ContractChangeType, onChange: (value: ContractChangeType) => void }) {
  return (
    <p>
      <label>
        종류{' '}
        <select value={value} onChange={(event) => onChange(event.target.value as ContractChangeType)}>
          {changeTypes.map((type) => <option key={type} value={type}>{changeTypeLabels[type]}</option>)}
        </select>
      </label>
    </p>
  )
}

// 전에 받은 사람이 목록에 없으면(사용 중지) 다시 고르게 한다
function AssigneeField({ approvers, value, onChange }: { approvers: Approver[], value: string, onChange: (value: string) => void }) {
  const selected = approvers.some((approver) => String(approver.userId) === value) ? value : ''

  return (
    <p>
      <label>
        받는 사람{' '}
        <select value={selected} required onChange={(event) => onChange(event.target.value)}>
          <option value="">선택</option>
          {approvers.map((approver) => <option key={approver.userId} value={approver.userId}>{approver.name}</option>)}
        </select>
      </label>
    </p>
  )
}
