/*
 * 1230_백종민_반려된 내용을 입력칸 값으로 바꾸고 종류에 맞는 요청 본문을 만드는 함수 추가
 */

import type {
  ApprovalCondition,
  ApprovalDetail,
  ContractChangeType,
  MgmtFeeItem
} from '../../types/approval'

// 입력칸에는 글자만 들어가므로 금액과 번호도 글자로 갖고 있다가 보낼 때 숫자로 바꾼다
export interface ResubmitValues {
  changeType: ContractChangeType
  startDate: string
  endDate: string
  amount: string
  deposit: string
  rentFreeStart: string
  rentFreeEnd: string
  mgmtAmounts: Record<number, string>
  assigneeId: string
}

export function isMasterLease(detail: ApprovalDetail): boolean {
  return detail.type === 'MASTER_LEASE'
}

// 보증금은 신규 계약과 마스터리스에서만 고칠 수 있다
export function hasDeposit(detail: ApprovalDetail): boolean {
  return isMasterLease(detail) || detail.changeType === 'NEW'
}

// 반려된 조건을 그대로 채워 두고 틀린 곳만 고치게 한다
export function toValues(detail: ApprovalDetail, condition: ApprovalCondition, contractDeposit: number | null): ResubmitValues {
  return {
    changeType: detail.changeType ?? 'NEW',
    startDate: condition.startDate,
    endDate: condition.endDate,
    amount: String(condition.monthlyPayment ?? condition.rent ?? ''),
    deposit: String(condition.deposit ?? contractDeposit ?? ''),
    rentFreeStart: condition.rentFreeStart ?? '',
    rentFreeEnd: condition.rentFreeEnd ?? '',
    mgmtAmounts: Object.fromEntries((condition.mgmtItems ?? []).map((item) => [item.itemId, String(item.amount)])),
    assigneeId: String(detail.assigneeId),
  }
}

// 지금은 안 쓰는 항목이어도 반려된 결재에 있었으면 입력칸을 보여 준다
export function mergeItems(items: MgmtFeeItem[], condition: ApprovalCondition): MgmtFeeItem[] {
  const removed = (condition.mgmtItems ?? [])
    .filter((used) => items.every((item) => item.id !== used.itemId))
    .map((used) => ({ id: used.itemId, name: used.name }))
  return [...items, ...removed]
}

// 주소는 하나인데 종류마다 받는 항목 이름이 다르다
export function toBody(detail: ApprovalDetail, values: ResubmitValues): object {
  if (isMasterLease(detail)) return toMasterLeaseBody(values)
  return detail.changeType === 'NEW' ? toNewContractBody(values) : toContractChangeBody(values)
}

function toMasterLeaseBody(values: ResubmitValues): object {
  return {
    startDate: values.startDate,
    endDate: values.endDate,
    monthlyPayment: Number(values.amount),
    deposit: Number(values.deposit),
    rentFreeStart: values.rentFreeStart || null,
    rentFreeEnd: values.rentFreeEnd || null,
    assigneeId: Number(values.assigneeId),
  }
}

function toNewContractBody(values: ResubmitValues): object {
  return {
    deposit: Number(values.deposit),
    startDate: values.startDate,
    endDate: values.endDate,
    rent: Number(values.amount),
    rentFreeStart: values.rentFreeStart || null,
    rentFreeEnd: values.rentFreeEnd || null,
    mgmtItems: toMgmtItems(values),
    assigneeId: Number(values.assigneeId),
  }
}

function toContractChangeBody(values: ResubmitValues): object {
  return {
    changeType: values.changeType,
    newStart: values.startDate,
    newEnd: values.endDate,
    newRent: Number(values.amount),
    newRentFreeStart: values.rentFreeStart || null,
    newRentFreeEnd: values.rentFreeEnd || null,
    mgmtItems: toMgmtItems(values),
    assigneeId: Number(values.assigneeId),
  }
}

// 비워 둔 관리비 항목은 보내지 않는다
function toMgmtItems(values: ResubmitValues): { itemId: number, amount: number }[] {
  return Object.entries(values.mgmtAmounts)
    .filter(([, amount]) => amount !== '')
    .map(([itemId, amount]) => ({ itemId: Number(itemId), amount: Number(amount) }))
}
