/*
 * 1224_이관용_전표 상세(분개줄) 생성
 */

import { useEffect, useState } from 'react'
import type { JournalEntryDetail, JournalLine } from '../../../types/journal'
import { formatWon } from '../../../utils/format'
import { getJournalEntry } from '../api'

interface JournalDetailProps {
  entryId: number
  onClose: () => void
}

// 분개줄의 차변이나 대변을 모두 더한다
function sum(lines: JournalLine[], side: 'debit' | 'credit'): number {
  let total = 0
  for (const line of lines) {
    total += line[side]
  }
  return total
}

export default function JournalDetail({ entryId, onClose }: JournalDetailProps) {
  const [detail, setDetail] = useState<JournalEntryDetail | null>(null)
  const [message, setMessage] = useState('')

  // 고른 전표가 바뀔 때마다 상세를 다시 조회한다
  useEffect(() => {
    let ignore = false
    setDetail(null)
    setMessage('')

    getJournalEntry(entryId)
      .then((result) => {
        if (!ignore) setDetail(result)
      })
      .catch((error: Error) => {
        if (!ignore) setMessage(error.message)
      })

    return () => {
      ignore = true
    }
  }, [entryId])

  return (
    <section>
      {message && <p role="status">{message}</p>}

      {detail && (
        <>
          <h3>{detail.entry.entryNo}</h3>
          <p>{detail.entry.entryDate} · {detail.entry.buildingName ?? '-'} · {detail.entry.sourceLabel}</p>
          <table border={1}>
            <thead>
              <tr>
                <th>계정</th>
                <th>차변</th>
                <th>대변</th>
              </tr>
            </thead>
            <tbody>
              {detail.lines.map((line, index) => (
                <tr key={index}>
                  <td>{line.accountName}</td>
                  <td>{line.debit > 0 && formatWon(line.debit)}</td>
                  <td>{line.credit > 0 && formatWon(line.credit)}</td>
                </tr>
              ))}
            </tbody>
            <tfoot>
              <tr>
                <th>합계</th>
                <td>{formatWon(sum(detail.lines, 'debit'))}</td>
                <td>{formatWon(sum(detail.lines, 'credit'))}</td>
              </tr>
            </tfoot>
          </table>
        </>
      )}

      <button type="button" onClick={onClose}>닫기</button>
    </section>
  )
}
