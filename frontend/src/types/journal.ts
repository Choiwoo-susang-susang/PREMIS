/*
 * 1224_이관용_전표 목록·상세 응답 타입 생성
 */

export type JournalEntryType = 'CHARGE' | 'RECEIPT' | 'EXPENSE'

// 전표 목록 한 줄 (JournalEntryResponse)
export interface JournalEntry {
  id: number
  entryNo: string
  entryDate: string
  accounts: string
  buildingName: string | null
  amount: number
  entryType: JournalEntryType
  status: 'POSTED' | 'CANCELLED'
  sourceId: number
  sourceLabel: string
}

// 전표 목록과 합계 (JournalEntryListResponse)
export interface JournalEntryList {
  content: JournalEntry[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  totalDebit: number
  totalCredit: number
}

// 분개줄 하나 (JournalEntryDetailResponse.Line)
export interface JournalLine {
  accountCode: string
  accountName: string
  debit: number
  credit: number
}

// 전표 상세 (JournalEntryDetailResponse)
export interface JournalEntryDetail {
  entry: JournalEntry
  lines: JournalLine[]
}

// 화면에서 고른 검색 조건. 빈 문자열은 전체를 뜻한다
export interface JournalFilter {
  from: string
  to: string
  buildingId: string
  entryType: '' | JournalEntryType
  accountCode: string
  entryNo: string
  page: number
}
