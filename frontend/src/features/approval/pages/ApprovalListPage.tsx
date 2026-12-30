/*
 * 1230_백종민_받은 결재와 올린 결재를 골라 보는 결재함 화면 추가
 */

import { useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import type { ApprovalFilter, ApprovalPageData } from '../../../types/approval'
import type { Role } from '../../../types/auth'
import { approvalStatusLabels, approvalTypeLabels } from '../../../constants/status'
import { useAuth } from '../../../hooks/useAuth'
import { getApprovals } from '../api'
import ApprovalTable from '../components/ApprovalTable'

const boxButtons: { value: ApprovalFilter['box'], label: string }[] = [
  { value: 'received', label: '받은 결재' },
  { value: 'sent', label: '올린 결재' },
  { value: '', label: '전체' },
]

export default function ApprovalListPage() {
  const { user } = useAuth()

  return user && <ApprovalList role={user.role} />
}

function ApprovalList({ role }: { role: Role }) {
  const [params, setParams] = useSearchParams()
  const [list, setList] = useState<ApprovalPageData | null>(null)
  const [message, setMessage] = useState('')
  const filter = readFilter(params, role)
  const query = params.toString()

  // 주소의 조건이 바뀌면 다시 부른다. 늦게 온 이전 응답은 버린다
  useEffect(() => {
    let active = true

    getApprovals(filter)
      .then((data) => { if (active) show(data, '') })
      .catch((error: Error) => { if (active) show(null, error.message) })

    return () => { active = false }
  }, [query, role])

  function show(data: ApprovalPageData | null, text: string) {
    setList(data)
    setMessage(text)
  }

  // 조건을 바꾸면 첫 쪽부터 다시 본다
  function change(next: Partial<ApprovalFilter>) {
    setParams(toQuery({ ...filter, page: 0, ...next }))
  }

  return (
    <>
      <h2>결재함</h2>
      <FilterBar filter={filter} onChange={change} />
      {message && <p role="status">{message}</p>}
      {list && (
        <>
          <ApprovalTable approvals={list.content} />
          <button type="button" disabled={filter.page === 0} onClick={() => change({ page: filter.page - 1 })}>이전</button>
          {' '}{filter.page + 1} / {Math.max(list.totalPages, 1)}{' '}
          <button type="button" disabled={filter.page + 1 >= list.totalPages} onClick={() => change({ page: filter.page + 1 })}>다음</button>
        </>
      )}
    </>
  )
}

interface FilterBarProps {
  filter: ApprovalFilter
  onChange: (next: Partial<ApprovalFilter>) => void
}

function FilterBar({ filter, onChange }: FilterBarProps) {
  return (
    <div>
      {boxButtons.map((button) => (
        <button
          key={button.label}
          type="button"
          disabled={filter.box === button.value}
          onClick={() => onChange({ box: button.value })}
        >
          {button.label}
        </button>
      ))}
      {' '}
      <label>
        상태{' '}
        <select value={filter.status} onChange={(event) => onChange({ status: event.target.value as ApprovalFilter['status'] })}>
          <option value="">전체</option>
          <Options labels={approvalStatusLabels} />
        </select>
      </label>
      {' '}
      <label>
        종류{' '}
        <select value={filter.type} onChange={(event) => onChange({ type: event.target.value as ApprovalFilter['type'] })}>
          <option value="">전체</option>
          <Options labels={approvalTypeLabels} />
        </select>
      </label>
    </div>
  )
}

function Options({ labels }: { labels: Record<string, string> }) {
  return Object.entries(labels).map(([value, label]) => <option key={value} value={value}>{label}</option>)
}

// 주소에 조건이 없으면 경영진은 받은 결재, 나머지는 올린 결재부터 보여 준다
function readFilter(params: URLSearchParams, role: Role): ApprovalFilter {
  const defaultBox = role === 'EXECUTIVE' ? 'received' : 'sent'
  return {
    box: (params.get('box') ?? defaultBox) as ApprovalFilter['box'],
    status: (params.get('status') ?? '') as ApprovalFilter['status'],
    type: (params.get('type') ?? '') as ApprovalFilter['type'],
    page: Number(params.get('page') ?? 0),
  }
}

function toQuery(filter: ApprovalFilter): Record<string, string> {
  return { box: filter.box, status: filter.status, type: filter.type, page: String(filter.page) }
}