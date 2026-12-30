/*
 * 1230_백종민_결재 목록과 상세에서 주고받는 값의 타입 추가
 */

export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'DISMISSED'
export type ApprovalType = 'CONTRACT_CHANGE' | 'MASTER_LEASE' | 'REPORT'
export type ContractChangeType = 'NEW' | 'RENEWAL' | 'CHANGE' | 'CORRECTION'
export type ApprovalAction = 'SUBMIT' | 'APPROVE' | 'REJECT' | 'RESUBMIT' | 'DISMISS'

// 화면에서 누르는 처리 버튼. 백엔드 주소의 마지막 글자와 같다
export type Decision = 'approve' | 'reject' | 'dismiss'

// 결재함 한 줄. changeType은 계약 결재에만 있다
export interface Approval {
  approvalId: number
  type: ApprovalType
  changeType: ContractChangeType | null
  targetName: string | null
  status: ApprovalStatus
  contractId: number | null
  requesterName: string
  assigneeId: number
  assigneeName: string
  createdAt: string
  decidedAt: string | null
}

export interface ApprovalPageData {
  content: Approval[]
  page: number
  totalElements: number
  totalPages: number
}

// 목록에서 고른 조건. 빈 문자열은 전체를 뜻한다
export interface ApprovalFilter {
  box: '' | 'received' | 'sent'
  status: '' | ApprovalStatus
  type: '' | ApprovalType
  page: number
}

export interface MgmtItemAmount {
  itemId: number
  name: string
  amount: number
}

// 계약이면 rent와 mgmtItems가, 마스터리스면 monthlyPayment와 deposit이 온다
export interface ApprovalCondition {
  startDate: string
  endDate: string
  rentFreeStart: string | null
  rentFreeEnd: string | null
  rent?: number
  mgmtItems?: MgmtItemAmount[]
  monthlyPayment?: number
  deposit?: number
}

export interface ApprovalEvent {
  action: ApprovalAction
  actorName: string
  comment: string | null
  createdAt: string
}

export interface ApprovalDetail extends Approval {
  rejectReason: string | null
  prevApprovalId: number | null
  before: ApprovalCondition | null
  after: ApprovalCondition | null
  events: ApprovalEvent[]
}

export interface Approver {
  userId: number
  name: string
}

export interface MgmtFeeItem {
  id: number
  name: string
}