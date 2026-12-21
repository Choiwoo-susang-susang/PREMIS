/*
 * 1217_백종민_로그인 확인 후 내 정보(/api/me)를 앱 전체에 나눠 주기
 * 1221_이관용_typescript로 변경
 */

import type { ReactNode } from 'react'
import type { AuthContextValue, AuthResult, User } from '../types/auth'
import { createContext, useEffect, useState } from 'react'
import keycloak, { initKeycloak } from './keycloak'
import { api } from '../api/client'

type AuthState = AuthResult
  | { status: 'loading', user: null }
  | { status: 'error', user: null, message: string }

export const AuthContext = createContext<AuthContextValue | null>(null)

let mePromise: Promise<AuthResult> | null = null

// 로그인 직후 /api/me를 한 번만 부름 이때 백엔드가 user_account를 만들거나 갱신한다
function loadMe() {
  if (!mePromise) {
    mePromise = initKeycloak()
      .catch(() => {
        throw new Error('로그인 서버(Keycloak)에 연결할 수 없습니다.')
      })
      .then(() => api('/api/me'))
      .then(async (response): Promise<AuthResult> => {
        if (response.status === 403) {
          return { status: 'forbidden', user: null }
        }

        if (!response.ok) {
          throw new Error(`내 정보를 불러오지 못했습니다. (${response.status})`)
        }

        const body: { data: User } = await response.json()

        return { status: 'ok', user: body.data }
      })
  }

  return mePromise
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [auth, setAuth] = useState<AuthState>({
    status: 'loading',
    user: null
  })

  useEffect(() => {
    loadMe()
      .then(setAuth)
      .catch((error) =>
        setAuth({
          status: 'error',
          user: null,
          message: error.message
        })
      )
  }, [])

  if (auth.status === 'loading') {
    return <p>로그인 확인 중...</p>
  }

  if (auth.status === 'error') {
    return (
      <div>
        <p>{auth.message}</p>
        <button onClick={() => window.location.reload()}>
          다시 시도
        </button>
      </div>
    )
  }

  const logout = () => keycloak.logout({ redirectUri: window.location.origin + '/'})

  return (

    <AuthContext.Provider value={{ ...auth, logout}}>
      {children}
    </AuthContext.Provider>
  )
}
