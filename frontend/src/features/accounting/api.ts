/*
 * 1224_이관용_전표 목록·상세 조회 호출 생성 (API-44, 45)
 */

import { api } from '../../api/client'
import type {
  JournalEntryDetail,
  JournalEntryList,
  JournalFilter
} from '../../types/journal'

// 공통 응답 { success, data, message }에서 data만 꺼낸다
async function getData<T>(path: string): Promise<T> {
  const response = await api(path)
  const body = await response.json().catch(() => null)

  if (!response.ok || !body?.success) {
    throw new Error(body?.message ?? '조회하지 못했습니다.')
  }

  return body.data
}

// 전표 목록과 합계
export function getJournalEntries(filter: JournalFilter): Promise<JournalEntryList> {
  const params = new URLSearchParams({
    from: filter.from,
    to: filter.to,
    page: String(filter.page)
  })

  // 고르지 않은 조건은 보내지 않는다
  if (filter.buildingId) params.set('buildingId', filter.buildingId)
  if (filter.entryType) params.set('entryType', filter.entryType)
  if (filter.accountCode) params.set('accountCode', filter.accountCode)
  if (filter.entryNo) params.set('entryNo', filter.entryNo)

  return getData(`/api/journal-entries?${params}`)
}

// 전표 상세
export function getJournalEntry(entryId: number): Promise<JournalEntryDetail> {
  return getData(`/api/journal-entries/${entryId}`)
}

// 건물 선택칸에 쓸 값
export interface BuildingOption {
  id: number
  name: string
}

// 건물 선택칸에 쓸 목록
export async function getBuildingOptions(): Promise<BuildingOption[]> {
  const list = await getData<{ content: BuildingOption[] }>('/api/buildings?size=100')
  return list.content
}
