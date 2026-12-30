/*
 * 1230_백종민_결재함 목록을 표로 보여 주는 컴포넌트 추가
 */

import { Link } from 'react-router-dom'
import type { Approval } from '../../../types/approval'
import { approvalKind, approvalStatusLabels } from '../../../constants/status'

export default function ApprovalTable({ approvals }: { approvals: Approval[] }) {
  if (approvals.length === 0) {
    return <p>결재가 없습니다.</p>
  }

  return (
    <table border={1}>
      <thead>
        <tr>
          <th>번호</th>
          <th>종류</th>
          <th>대상</th>
          <th>상태</th>
          <th>올린 사람</th>
          <th>받은 사람</th>
          <th>올린 날</th>
          <th>처리한 날</th>
        </tr>
      </thead>
      <tbody>
        {approvals.map((approval) => <ApprovalRow key={approval.approvalId} approval={approval} />)}
      </tbody>
    </table>
  )
}

function ApprovalRow({ approval }: { approval: Approval }) {
  return (
    <tr>
      <td>{approval.approvalId}</td>
      <td>{approvalKind(approval)}</td>
      <td><Link to={`/approvals/${approval.approvalId}`}>{approval.targetName ?? '상세 보기'}</Link></td>
      <td>{approvalStatusLabels[approval.status]}</td>
      <td>{approval.requesterName}</td>
      <td>{approval.assigneeName}</td>
      <td>{new Date(approval.createdAt).toLocaleString()}</td>
      <td>{approval.decidedAt ? new Date(approval.decidedAt).toLocaleString() : '-'}</td>
    </tr>
  )
}