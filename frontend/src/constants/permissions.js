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

export function canRegisterBuilding(role) {
  return role === 'PM'
}


export function checkPermission(allowed, setMessage) {
  if (allowed === true) {
    return true
  }

  setMessage(accessDeniedMessage)
  return false
}