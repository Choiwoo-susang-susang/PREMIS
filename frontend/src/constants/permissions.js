/*
 * 1220_공통 접근 허용 역할 정의
 */



export const businessRoles = [
  'PM',
  'EXECUTIVE',
  'ACCOUNTANT'
]

export const allRoles = [
  ...businessRoles,
  'ADMIN'
]

export const accessDeniedMessage = '권한이 없어요'

export function checkPermission(allowed, setMessage) {
  if (allowed === true) {
    return true
  }

  setMessage(accessDeniedMessage)
  return false
}

//======= PM 권한 =======
// API-17, 18, 19, 22, 24, 25, 89, 91
// 건물·호실·소유주
export function canManageBuilding(role) {
  return role === 'PM'
}

// API-29, 30, 31
// 임차인
export function canManageTenant(role) {
  return role === 'PM'
}

// API-33, 58, 63, 85, 87
// 계약 등록·변경 상신·재상신·첨부·만기 대응
export function canManageContract(role) {
  return role === 'PM'
}


//======= 경영진 권한 =======
// API-61, 62
// 승인·반려 (수신자 여부 별도 확인)
export function canProcessApproval(role) {
  return role === 'EXECUTIVE'
}

// API-79, 80
// 보고서 코멘트
export function canManageReportComment(role) {
  return role === 'EXECUTIVE'
}

//======= 회계 권한 =======
// API-39, 42, 43
// 입금·수납
export function canManagePayment(role) {
  return role === 'ACCOUNTANT'
}

// API-46
// 운영비 반영
export function canImportExpenses(role) {
  return role === 'ACCOUNTANT'
}

// API-66, 67, 68
// 월마감
export function canManageMonthClose(role) {
  return role === 'ACCOUNTANT'
}

// API-72
// 월간 보고서 생성
export function canCreateMonthlyReport(role) {
  return role === 'ACCOUNTANT'
}

// API-93
// 청구 재발행
export function canReissueInvoice(role) {
  return role === 'ACCOUNTANT'
}

//======= 시스템 관리자 권한 =======
// API-12
// 배치 실행
export function canRunBatch(role) {
  return role === 'ADMIN'
}


//======= 비지니스 역할 권한 =======
// API-73, 76, 77
// 이관 적재·검사·확정
export function canProcessMigration(role) {
  return businessRoles.includes(role)
}

// API-81, 84
// 홈 위젯·즐겨찾기
export function canManagePreferences(role) {
  return businessRoles.includes(role)
}

// API-57
// 대시보드 토큰 발급
export function canAccessDashboard(role) {
  return businessRoles.includes(role)
}

// API-78
// 임차인 이탈 시뮬레이션
export function canSimulateTenantChurn(role) {
  return businessRoles.includes(role)
}




//======= 공용(개인) 권한 =======
// API-07, 82
// 알림 읽음 (본인 알림만)
export function canMarkNotificationsRead(role) {
  return allRoles.includes(role)
}
export function canUpload(role, type) {
  if (type === 'DEPOSIT' || type === 'EXPENSE') {
    return role === 'ACCOUNTANT'
  }

  if (type === 'LEGACY_CONTRACT' || type === 'LEGACY_PAYMENT') {
    return allRoles.includes(role)
  }

  return false
}
