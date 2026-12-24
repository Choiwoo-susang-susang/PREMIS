/*
 * 1224_이관용_전표 조회 화면 생성 (조회만 한다)
 */

import { useEffect, useState } from 'react'
import type { JournalEntryList, JournalFilter } from '../../../types/journal'
import { getJournalEntries } from '../api'
import JournalTable from '../components/JournalTable'

const initialFilter: JournalFilter = {
  from: '2026-11-01',
  to: '2026-11-30',
  buildingId: '',
  entryType: '',
  accountCode: '',
  entryNo: '',
  page: 0,
}

export default function JournalListPage() {
  const [list, setList] = useState<JournalEntryList | null>(null)
  const [message, setMessage] = useState('')

  // 화면이 처음 열릴 때 전표를 조회한다
  useEffect(() => {
    getJournalEntries(initialFilter)
      .then((result) => setList(result))
      .catch((error: Error) => setMessage(error.message))
  }, [])

  return (
    <>
      <h2>전표</h2>
      {message && <p role="status">{message}</p>}
      {list && list.content.length === 0 && <p>조회 결과 없음</p>}
      {list && list.content.length > 0 && <JournalTable entries={list.content} />}
    </>
  )
}
