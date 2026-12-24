/*
 * 1224_이관용_전표 목록 표 생성
 */

import type { JournalEntry } from '../../../types/journal'
import { formatWon } from '../../../utils/format'

interface JournalTableProps {
  entries: JournalEntry[]
}

export default function JournalTable({ entries }: JournalTableProps) {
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
              {entry.entryNo}
              {entry.status === 'CANCELLED' && ' (취소)'}
            </td>
            <td>{entry.entryDate}</td>
            <td>{entry.accounts}</td>
            <td>{entry.buildingName ?? '-'}</td>
            <td>{formatWon(entry.amount)}</td>
            <td>{entry.sourceLabel}</td>
          </tr>
        ))}
      </tbody>
    </table>
  )
}
