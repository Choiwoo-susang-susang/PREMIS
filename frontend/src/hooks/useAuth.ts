/*
 * 1217_백종민_어느 화면에서든 내 정보 꺼내 쓰기
 * 1221_이관용_typescript로 변경
 */


import { useContext } from 'react'
import { AuthContext } from '../auth/AuthProvider'

// 사용 예: const { user } = useAuth()  →  user.username, user.name, user.email, user.role
export function useAuth() {
  const auth = useContext(AuthContext)

  if (!auth) {
    throw new Error('useAuth는 AuthProvider 안에서 사용해야 합니다.')
  }

  return auth
}
