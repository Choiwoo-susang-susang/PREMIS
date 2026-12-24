/*
 * 1224_이관용_금액 표시 형식 생성
 */

// 4749200 → 4,749,200원
export function formatWon(amount: number): string {
  return `${amount.toLocaleString('ko-KR')}원`
}
