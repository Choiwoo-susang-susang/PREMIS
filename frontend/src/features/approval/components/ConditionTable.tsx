/*
 * 1230_백종민_결재로 바뀌는 조건을 기존과 새 조건으로 나란히 보여 주는 표 추가
 */

import type { ApprovalCondition, MgmtItemAmount } from '../../../types/approval'
import { formatWon } from '../../../utils/format'

interface ConditionTableProps {
  before: ApprovalCondition | null
  after: ApprovalCondition | null
}

export default function ConditionTable({ before, after }: ConditionTableProps) {
  if (!after) {
    return <p>보여 줄 조건이 없습니다.</p>
  }

  return (
    <table border={1}>
      <thead>
        <tr>
          <th>항목</th>
          <th>기존 조건</th>
          <th>새 조건</th>
        </tr>
      </thead>
      <tbody>
        {toRows(after).map((label) => (
          <ConditionRow key={label} label={label} before={before && toText(before, label)} after={toText(after, label)} />
        ))}
      </tbody>
    </table>
  )
}

// 기존 조건과 달라진 값은 굵게 보여 준다
function ConditionRow({ label, before, after }: { label: string, before: string | null, after: string }) {
  const changed = before !== null && before !== after

  return (
    <tr>
      <th>{label}</th>
      <td>{before ?? '-'}</td>
      <td>{changed ? <strong>{after}</strong> : after}</td>
    </tr>
  )
}

// 마스터리스에만 월 지급액이 있다
function toRows(condition: ApprovalCondition): string[] {
  return condition.monthlyPayment === undefined
    ? ['기간', '임대료', '렌트프리', '관리비']
    : ['기간', '월 지급액', '보증금', '렌트프리']
}

function toText(condition: ApprovalCondition, label: string): string {
  switch (label) {
    case '기간': return toPeriod(condition.startDate, condition.endDate)
    case '임대료': return formatWon(condition.rent ?? 0)
    case '월 지급액': return formatWon(condition.monthlyPayment ?? 0)
    case '보증금': return formatWon(condition.deposit ?? 0)
    case '렌트프리': return toPeriod(condition.rentFreeStart, condition.rentFreeEnd)
    default: return toMgmtText(condition.mgmtItems ?? [])
  }
}

function toPeriod(start: string | null, end: string | null): string {
  return start && end ? `${start} ~ ${end}` : '없음'
}

function toMgmtText(items: MgmtItemAmount[]): string {
  return items.length > 0
    ? items.map((item) => `${item.name} ${formatWon(item.amount)}`).join(', ')
    : '없음'
}