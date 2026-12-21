/*
 * 1220_이관용_공통 접근 허용 역할 정의
 * 1221_이관용_typescript로 변경
 */


import type { Role } from '../types/auth'
import type { UploadType } from '../types/upload'

export type SetMessage = (message: string) => void

export const businessRoles: readonly Role[] = ['PM', 'EXECUTIVE', 'ACCOUNTANT']
export const allRoles: readonly Role[] = [...businessRoles, 'ADMIN']

export const accessDeniedMessage = '권한이 없어요'

export function checkPermission(allowed: boolean, setMessage: SetMessage): boolean {
  if (allowed === true) {
    return true
  }

  setMessage(accessDeniedMessage)
  return false
}

export function canUpload(role: Role, type: UploadType): boolean {
  if (type === 'DEPOSIT' || type === 'EXPENSE') {
    return role === 'ACCOUNTANT'
  }

  if (type === 'LEGACY_CONTRACT' || type === 'LEGACY_PAYMENT') {
    return allRoles.includes(role)
  }

  return false
}

//======= PM 권한 =======
// API-17, 18, 19, 22, 24, 25, 89, 91. 건물·호실·소유주
export function canManageBuilding(role: Role): boolean {
  return role === 'PM'
}

// API-29, 30, 31. 임차인
export function canManageTenant(role: Role): boolean {
  return role === 'PM'
}

// API-33, 58, 63, 85, 87. 계약 등록·변경 상신·재상신·첨부·만기 대응
export function canManageContract(role: Role): boolean {
  return role === 'PM'
}

//======= 경영진 권한 =======
// API-61, 62. 승인·반려 (수신자 여부 별도 확인)
export function canProcessApproval(role: Role): boolean {
  return role === 'EXECUTIVE'
}

// API-79, 80. 보고서 코멘트
export function canManageReportComment(role: Role): boolean {
  return role === 'EXECUTIVE'
}

//======= 회계 권한 =======
// API-39, 42, 43. 입금·수납
export function canManagePayment(role: Role): boolean {
  return role === 'ACCOUNTANT'
}

// API-46. 운영비 반영
export function canImportExpenses(role: Role): boolean {
  return role === 'ACCOUNTANT'
}

// API-66, 67, 68. 월마감
export function canManageMonthClose(role: Role): boolean {
  return role === 'ACCOUNTANT'
}

// API-72. 월간 보고서 생성
export function canCreateMonthlyReport(role: Role): boolean {
  return role === 'ACCOUNTANT'
}

// API-93. 청구 재발행
export function canReissueInvoice(role: Role): boolean {
  return role === 'ACCOUNTANT'
}


//======= 시스템관리자 권한 =======
// API-12. 배치 실행
export function canRunBatch(role: Role): boolean {
  return role === 'ADMIN'
}


//=======업무 역할 공통 권한 =======
// API-73, 76, 77. 이관 적재·검사·확정
export function canProcessMigration(role: Role): boolean {
  return businessRoles.includes(role)
}

// API-81, 84. 홈 위젯·즐겨찾기
export function canManagePreferences(role: Role): boolean {
  return businessRoles.includes(role)
}

// API-57. 대시보드 토큰 발급
export function canAccessDashboard(role: Role): boolean {
  return businessRoles.includes(role)
}

// API-78. 이탈 시뮬레이션
export function canSimulateTenantChurn(role: Role): boolean {
  return businessRoles.includes(role)
}

//=======전체 역할 공통 권한 =======
// API-07, 82. 알림 읽음 (본인 알림만)
export function canMarkNotificationsRead(role: Role): boolean {
  return allRoles.includes(role)
}
