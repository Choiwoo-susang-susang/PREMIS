/*
 * 1224_이관용_전표 목록 표 생성
 */

import { Link } from 'react-router-dom'
import type { JournalEntry } from '../../../types/journal'
import { formatWon } from '../../../utils/format'

// 전표를 만든 원래 기록의 화면 주소. 뒤에 원래 기록의 id를 붙인다
const sourcePaths = {
  CHARGE: '/invoices?invoiceId=',
  RECEIPT: '/payments?allocationId=',
  EXPENSE: '/expenses?expenseEntryId=',
}

interface JournalTableProps {
  entries: JournalEntry[]
  onSelect: (entryId: number) => void
}

export default function JournalTable({ entries, onSelect }: JournalTableProps) {
  return (
    <table border={1}>
      <thead>
        <tr>
          <th>전표번호</th>
          <th>일자</th>
          <th>계정</th>
          <th>건물</th>
          <th>금액</th>
          <th>원래 기록</th>
        </tr>
      </thead>
      <tbody>
        {entries.map((entry) => (
          <tr key={entry.id}>
            <td>
              <button type="button" onClick={() => onSelect(entry.id)}>
                {entry.entryNo}
              </button>
              {entry.status === 'CANCELLED' && ' (취소)'}
            </td>
            <td>{entry.entryDate}</td>
            <td>{entry.accounts}</td>
            <td>{entry.buildingName ?? '-'}</td>
            <td>{formatWon(entry.amount)}</td>
            <td>
              <Link to={sourcePaths[entry.entryType] + entry.sourceId}>{entry.sourceLabel}</Link>
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
