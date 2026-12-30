/*
 * 1230_백종민_경영진이 의견을 적고 승인, 반려, 기각하는 입력칸 추가
 */

import { useState } from 'react'
import type { ApprovalDetail, Decision } from '../../../types/approval'
import { decideApproval } from '../api'

interface DecisionFormProps {
  detail: ApprovalDetail
  onDecided: (detail: ApprovalDetail) => void
}

const decisionLabels: Record<Decision, string> = {
  approve: '승인',
  reject: '반려',
  dismiss: '기각',
}

export default function DecisionForm({ detail, onDecided }: DecisionFormProps) {
  const [text, setText] = useState('')
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')

  async function decide(decision: Decision) {
    const problem = findProblem(decision, text)
    if (problem) {
      setMessage(problem)
    } else if (window.confirm(`${decisionLabels[decision]}할까요? 처리한 뒤에는 되돌릴 수 없습니다.`)) {
      await send(decision)
    }
  }

  // 처리하는 동안 버튼을 막아 두 번 눌리지 않게 한다
  async function send(decision: Decision) {
    setBusy(true)
    try {
      onDecided(await decideApproval(detail.approvalId, decision, text.trim()))
    } catch (error) {
      setMessage(error instanceof Error ? error.message : '요청을 처리하지 못했습니다.')
      setBusy(false)
    }
  }

  return (
    <section>
      <h3>결재 처리</h3>
      <label>
        의견 (반려·기각은 꼭 적어야 함)<br />
        <textarea value={text} rows={3} cols={50} onChange={(event) => setText(event.target.value)} />
      </label>
      <div>
        {decisionsFor(detail).map((decision) => (
          <button key={decision} type="button" disabled={busy} onClick={() => decide(decision)}>
            {decisionLabels[decision]}
          </button>
        ))}
      </div>
      {message && <p role="alert">{message}</p>}
    </section>
  )
}

// 월간 보고서는 기각이 없다
function decisionsFor(detail: ApprovalDetail): Decision[] {
  return detail.type === 'REPORT' ? ['approve', 'reject'] : ['approve', 'reject', 'dismiss']
}

function findProblem(decision: Decision, text: string): string | null {
  return decision !== 'approve' && text.trim() === ''
    ? `${decisionLabels[decision]} 사유를 입력해 주세요.`
    : null
}
