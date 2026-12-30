/*
 * 1230_백종민_결재 목록, 상세, 처리, 다시 올리기 API 호출 추가
 */

import type {
  ApprovalDetail,
  ApprovalFilter,
  ApprovalPageData,
  Approver,
  Decision,
  MgmtFeeItem
} from '../../types/approval'
import { api } from '../../api/client'

export async function getApprovals(filter: ApprovalFilter): Promise<ApprovalPageData> {
  return readData(await api(`/api/approvals?${toParams(filter)}`))
}

export async function getApproval(approvalId: string): Promise<ApprovalDetail> {
  return readData(await api(`/api/approvals/${approvalId}`))
}

// 결재를 받을 수 있는 경영진
export async function getApprovers(): Promise<Approver[]> {
  return readData(await api('/api/approvers'))
}

export async function getMgmtFeeItems(): Promise<MgmtFeeItem[]> {
  return readData(await api('/api/mgmt-fee-items?isActive=true'))
}

// 결재 상세에는 임대 계약의 보증금이 없어서 계약 상세에서 가져온다
export async function getContractDeposit(contractId: number): Promise<number> {
  const contract = await readData<{ deposit: number }>(await api(`/api/contracts/${contractId}`))
  return contract.deposit
}

// 승인은 의견(comment), 반려와 기각은 사유(reason)로 보낸다
export function decideApproval(approvalId: number, decision: Decision, text: string): Promise<ApprovalDetail> {
  const body = decision === 'approve' ? { comment: text } : { reason: text }
  return post(`/api/approvals/${approvalId}/${decision}`, body)
}

// 새로 만들어진 결재 번호를 돌려준다
export async function resubmitApproval(approvalId: number, body: object): Promise<number> {
  const created = await post<{ approvalId: number }>(`/api/approvals/${approvalId}/resubmit`, body)
  return created.approvalId
}

async function post<T>(path: string, body: object): Promise<T> {
  return readData(await api(path, { method: 'POST', body: JSON.stringify(body) }))
}

// 고르지 않은 조건은 보내지 않는다
function toParams(filter: ApprovalFilter): URLSearchParams {
  const params = new URLSearchParams({ page: String(filter.page) })
  if (filter.box) params.set('box', filter.box)
  if (filter.status) params.set('status', filter.status)
  if (filter.type) params.set('type', filter.type)
  return params
}

// 백엔드 공통 응답에서 data만 꺼낸다. 실패면 백엔드가 준 안내 문구로 오류를 낸다
async function readData<T>(response: Response): Promise<T> {
  const body = await response.json().catch(() => null)

  if (!response.ok) {
    throw new Error(errorMessage(body))
  }

  return body.data
}

// 입력값이 틀리면 data에 항목별 문구가 온다. 그때는 그 문구를 보여 준다
function errorMessage(body: { data: Record<string, string> | null, message: string | null } | null): string {
  const fieldMessages = Object.values(body?.data ?? {})
  return fieldMessages.length > 0
    ? fieldMessages.join(' ')
    : body?.message ?? '요청을 처리하지 못했습니다.'
}