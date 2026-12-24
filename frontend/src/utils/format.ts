/*
 * 1224_이관용_금액 표시 형식 생성
 */

// 4749200 → 4,749,200원
export function formatWon(amount: number): string {
  return `${amount.toLocaleString('ko-KR')}원`
}
// Date → 2026-12-01
export function formatDate(date: Date): string {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}