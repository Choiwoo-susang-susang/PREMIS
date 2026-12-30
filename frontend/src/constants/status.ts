/*
 * 1230_백종민_결재 상태, 종류, 이력을 화면에 한글로 보여 줄 이름 추가
 */

import type {
  Approval,
  ApprovalAction,
  ApprovalStatus,
  ApprovalType,
  ContractChangeType
} from '../types/approval'

export const approvalStatusLabels: Record<ApprovalStatus, string> = {
  PENDING: '대기',
  APPROVED: '승인',
  REJECTED: '반려',
  DISMISSED: '기각',
}

export const approvalTypeLabels: Record<ApprovalType, string> = {
  CONTRACT_CHANGE: '계약',
  MASTER_LEASE: '마스터리스',
  REPORT: '월간 보고서',
}

export const changeTypeLabels: Record<ContractChangeType, string> = {
  NEW: '신규',
  RENEWAL: '갱신',
  CHANGE: '변경',
  CORRECTION: '정정',
}

export const approvalActionLabels: Record<ApprovalAction, string> = {
  SUBMIT: '올림',
  APPROVE: '승인',
  REJECT: '반려',
  RESUBMIT: '다시 올림',
  DISMISS: '기각',
}

// 계약이면 "계약 신규"처럼 무엇을 올렸는지까지 붙인다
export function approvalKind(approval: Approval): string {
  const type = approvalTypeLabels[approval.type]
  return approval.changeType ? `${type} ${changeTypeLabels[approval.changeType]}` : type
}
