/*
 * 1224_이관용_전표 조회 화면 생성 (조회만 한다)
 */

import { useEffect, useState } from 'react'
import type { SubmitEvent } from 'react'
import type { JournalEntryList, JournalFilter } from '../../../types/journal'
import { accountOptions } from '../../../constants/accounts'
import { formatDate, formatWon } from '../../../utils/format'
import { getBuildingOptions, getJournalEntries } from '../api'
import type { BuildingOption } from '../api'
import JournalDetail from '../components/JournalDetail'
import JournalTable from '../components/JournalTable'



const today = new Date()

// 처음에는 이번 달 1일부터 말일까지 조회한다
const initialFilter: JournalFilter = {
  from: formatDate(new Date(today.getFullYear(), today.getMonth(), 1)),
  to: formatDate(new Date(today.getFullYear(), today.getMonth() + 1, 0)),
  buildingId: '',
  entryType: '',
  accountCode: '',
  entryNo: '',
  page: 0,
}

// 종류 버튼
const typeButtons: { value: JournalFilter['entryType']; label: string }[] = [
  { value: '', label: '전체' },
  { value: 'CHARGE', label: '청구' },
  { value: 'RECEIPT', label: '입금' },
  { value: 'EXPENSE', label: '운영비' },
]

export default function JournalListPage() {
  const [filter, setFilter] = useState(initialFilter) 
  const [list, setList] = useState<JournalEntryList | null>(null)
  const [message, setMessage] = useState('')

 const [buildings, setBuildings] = useState<BuildingOption[]>([])
 const [entryNoInput, setEntryNoInput] = useState('')
 const [selectedId, setSelectedId] = useState<number | null>(null)



  // 화면이 처음 열릴 때 건물 목록을 한 번 받아 온다
  useEffect(() => {
    getBuildingOptions()
      .then((result) => setBuildings(result))
      .catch((error: Error) => setMessage(error.message))
  }, [])


  // 검색 조건이 바뀔 때마다 전표를 다시 조회한다
  useEffect(() => {
    if (!filter.from || !filter.to || filter.from > filter.to) {
      setList(null)
      setMessage('조회 기간을 확인해 주세요.')
      return
    }

    // 조건을 빠르게 바꾸면 먼저 보낸 요청의 늦은 답은 버린다
    let ignore = false
    setMessage('')

    getJournalEntries(filter)
      .then((result) => {
        if (!ignore) setList(result)
      })
      .catch((error: Error) => {
        if (!ignore) {
          setList(null)
          setMessage(error.message)
        }
      })

    return () => {
      ignore = true
    }
  }, [filter])

  // 조건을 바꾸면 첫 페이지부터 다시 보고, 열어 둔 상세는 닫는다
  function changeFilter(change: Partial<JournalFilter>) {
    setFilter({ ...filter, page: 0, ...change })
    setSelectedId(null)
  }



  // [검색]을 누르면 적어 둔 전표번호로 찾는다
  function handleSearch(event: SubmitEvent) {
    event.preventDefault()
    changeFilter({ entryNo: entryNoInput.trim() })
  }


  return (
    <>
      <h2>전표</h2>

      {/* 종류 */}
      <div>
        {typeButtons.map((button) => (
          <button
            key={button.label}
            type="button"
            disabled={filter.entryType === button.value}
            onClick={() => changeFilter({ entryType: button.value })}
          >
            {button.label}
          </button>
        ))}
      </div>

      {/* 기간 */}
      <div>
        기간{' '}
        <input
          type="date"
          aria-label="시작일"
          value={filter.from}
          onChange={(event) => changeFilter({ from: event.target.value })}
        />
        {' ~ '}
        <input
          type="date"
          aria-label="종료일"
          value={filter.to}
          onChange={(event) => changeFilter({ to: event.target.value })}
        />
      </div>


      {/* 건물과 계정 */}
      <div>
        <label>
          건물{' '}
          <select
            value={filter.buildingId}
            onChange={(event) => changeFilter({ buildingId: event.target.value })}
          >
            <option value="">전체 건물</option>
            {buildings.map((building) => (
              <option key={building.id} value={building.id}>{building.name}</option>
            ))}
          </select>
        </label>
        {' '}
        <label>
          계정{' '}
          <select
            value={filter.accountCode}
            onChange={(event) => changeFilter({ accountCode: event.target.value })}
          >
            <option value="">전체 계정</option>
            {accountOptions.map((account) => (
              <option key={account.code} value={account.code}>{account.name}</option>
            ))}
          </select>
        </label>
      </div>


      {/* 전표번호 */}
      <form onSubmit={handleSearch}>
        <label>
          전표번호{' '}
          <input
            value={entryNoInput}
            placeholder="JE-202611-000028"
            onChange={(event) => setEntryNoInput(event.target.value)}
          />
        </label>
        {' '}
        <button type="submit">검색</button>
      </form>



     
           {message && <p role="status">{message}</p>}
      {list && list.content.length === 0 && <p>조회 결과 없음</p>}
      {list && list.content.length > 0 && (
        <>
          <p>
            {list.totalElements}건 · 차변 합계 {formatWon(list.totalDebit)} · 대변 합계 {formatWon(list.totalCredit)} (취소 전표 제외)
          </p>

          <div style={{ display: 'flex', gap: 24, alignItems: 'flex-start' }}>
            <JournalTable entries={list.content} onSelect={setSelectedId} />
            {selectedId !== null && (
              <JournalDetail entryId={selectedId} onClose={() => setSelectedId(null)} />
            )}
          </div>

          <div>
            <button
              type="button"
              disabled={filter.page === 0}
              onClick={() => changeFilter({ page: filter.page - 1 })}
            >
              이전
            </button>
            {' '}{filter.page + 1} / {list.totalPages}{' '}
            <button
              type="button"
              disabled={filter.page + 1 >= list.totalPages}
              onClick={() => changeFilter({ page: filter.page + 1 })}
            >
              다음
            </button>
          </div>
        </>
      )}

    </>
  )
}
