/*
 * 1217_백종민_어느 화면에서든 내 정보 꺼내 쓰기
 */


import { useContext } from 'react'
import { AuthContext } from '../auth/AuthProvider'

// 사용 예: const { user } = useAuth()  →  user.username, user.name, user.email, user.role
export function useAuth() {
  return useContext(AuthContext)
}