/*
 * 1224_이관용_전표에 쓰는 계정 목록 생성
 */

// DB의 계정과목과 코드가 같아야 한다. 계정이 늘면 여기에도 추가한다
export const accountOptions = [
  { code: '103', name: '보통예금' },
  { code: '120', name: '미수금' },
  { code: '202', name: '건물' },
  { code: '253', name: '미지급금' },
  { code: '255', name: '부가세예수금' },
  { code: '401', name: '임대수익' },
  { code: '402', name: '관리비수익' },
  { code: '815', name: '수도광열비' },
  { code: '817', name: '세금과공과' },
  { code: '819', name: '지급임차료' },
  { code: '820', name: '수선비' },
  { code: '821', name: '보험료' },
  { code: '831', name: '지급수수료' },
]
