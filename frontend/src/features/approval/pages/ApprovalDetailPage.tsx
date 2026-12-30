/*
 * 1230_백종민_결재 내용을 보고 승인, 반려, 기각하는 결재 상세 화면 추가
 * 1230_백종민_반려된 결재를 고쳐서 다시 올리는 버튼 추가
 */

import { useEffect, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import type { ApprovalDetail } from '../../../types/approval'
import type { Role } from '../../../types/auth'
import { canManageContract, canProcessApproval } from '../../../constants/permissions'
import { approvalKind, approvalStatusLabels } from '../../../constants/status'
import { useAuth } from '../../../hooks/useAuth'
import { formatWon } from '../../../utils/format'
import { getApproval, getContractDeposit } from '../api'
import ApprovalHistory from '../components/ApprovalHistory'
import ConditionTable from '../components/ConditionTable'
import DecisionForm from '../components/DecisionForm'
import ResubmitForm from '../components/ResubmitForm'

// key를 주면 다른 결재로 옮길 때 화면을 처음부터 새로 그린다
export default function ApprovalDetailPage() {
  const { user } = useAuth()
  const { approvalId } = useParams()

  return user && approvalId && <ApprovalView key={approvalId} approvalId={approvalId} role={user.role} />
}

function ApprovalView({ approvalId, role }: { approvalId: string, role: Role }) {
  const [detail, setDetail] = useState<ApprovalDetail | null>(null)
  const [deposit, setDeposit] = useState<number | null>(null)
  const [message, setMessage] = useState('')
  const [editing, setEditing] = useState(false)
  const navigate = useNavigate()

  useEffect(() => {
    let active = true

    loadAll(approvalId)
      .then((loaded) => {
        if (!active) return
        setDetail(loaded.detail)
        setDeposit(loaded.deposit)
      })
      .catch((error: Error) => { if (active) setMessage(error.message) })

    return () => { active = false }
  }, [approvalId])

  return (
    <>
      <h2>결재 상세</h2>
      <p><Link to="/approvals">결재함</Link></p>
      {message && <p role="status">{message}</p>}
      {detail && (
        <>
          <Summary detail={detail} deposit={deposit} />
          <h3>조건</h3>
          <ConditionTable before={detail.before} after={detail.after} />
          <h3>이력</h3>
          <ApprovalHistory events={detail.events} />
          {canDecide(detail, role) && <DecisionForm detail={detail} onDecided={setDetail} />}
          {canResubmit(detail, role) && !editing && (
            <button type="button" onClick={() => setEditing(true)}>고쳐서 다시 올리기</button>
          )}
          {editing && detail.after && (
            <ResubmitForm
              detail={detail}
              condition={detail.after}
              contractDeposit={deposit}
              onResubmitted={(newId) => navigate(`/approvals/${newId}`)}
            />
          )}
        </>
      )}
    </>
  )
}

function Summary({ detail, deposit }: { detail: ApprovalDetail, deposit: number | null }) {
  return (
    <ul>
      <li>번호: {detail.approvalId}</li>
      <li>종류: {approvalKind(detail)}</li>
      <li>대상: {detail.targetName ?? '-'}</li>
      <li>상태: <strong>{approvalStatusLabels[detail.status]}</strong></li>
      <li>올린 사람: {detail.requesterName} → 받은 사람: {detail.assigneeName}</li>
      {deposit !== null && <li>계약에 적힌 보증금(지금): {formatWon(deposit)}</li>}
      {detail.rejectReason && <li>{approvalStatusLabels[detail.status]} 사유: {detail.rejectReason}</li>}
      {detail.prevApprovalId && (
        <li>이전 결재: <Link to={`/approvals/${detail.prevApprovalId}`}>{detail.prevApprovalId}번</Link></li>
      )}
    </ul>
  )
}

// 임대 계약 결재면 계약에 적힌 보증금도 같이 가져온다
async function loadAll(approvalId: string) {
  const detail = await getApproval(approvalId)
  const deposit = detail.contractId === null ? null : await getContractDeposit(detail.contractId)
  return { detail, deposit }
}

function canDecide(detail: ApprovalDetail, role: Role): boolean {
  return detail.status === 'PENDING' && canProcessApproval(role)
}

// 월간 보고서는 월마감에서 다시 만들므로 여기서 다시 올리지 않는다
function canResubmit(detail: ApprovalDetail, role: Role): boolean {
  return detail.status === 'REJECTED' && detail.type !== 'REPORT' && canManageContract(role)
}
