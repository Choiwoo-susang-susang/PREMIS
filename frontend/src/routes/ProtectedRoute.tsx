/*
 * 1217_백종민_업무 역할이 없거나 허용 역할이 아니면 접근 거부 화면 보여 주기
 * 1221_이관용_typescript로 변경
 */

import type { ReactNode } from 'react'
import type { Role } from '../types/auth'
import { useAuth } from '../hooks/useAuth'


// roles를 주면 그 역할만 통과. 예: <ProtectedRoute roles={['ACCOUNTANT']}>...</ProtectedRoute>
interface ProtectedRouteProps {
  roles?: readonly Role[]
  children: ReactNode
}

export default function ProtectedRoute({ roles, children }: ProtectedRouteProps) {
  const { status, user, logout } = useAuth()

  const denied = status === 'forbidden' || (roles && !roles.includes(user.role))
  if (denied) {
    return (
      <div>
        <p>접근 권한이 없습니다. 업무 역할이 지정된 계정만 사용할 수 있습니다. 시스템 관리자에게 문의하세요.</p>
        <button onClick={logout}>로그아웃</button> {}
      </div>
    )
  }
  return children
}