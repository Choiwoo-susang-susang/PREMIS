/*
 * 1230_백종민_누가 언제 올리고 처리했는지 결재 이력을 보여 주는 컴포넌트 추가
 */

import type { ApprovalEvent } from '../../../types/approval'
import { approvalActionLabels } from '../../../constants/status'

export default function ApprovalHistory({ events }: { events: ApprovalEvent[] }) {
  return (
    <ul>
      {events.map((event) => (
        <li key={event.createdAt + event.action}>
          {new Date(event.createdAt).toLocaleString()} · {event.actorName} · {approvalActionLabels[event.action]}
          {event.comment && ` · ${event.comment}`}
        </li>
      ))}
    </ul>
  )
}