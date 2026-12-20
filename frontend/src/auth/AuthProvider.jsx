/*
 * 1217_백종민_로그인 확인 후 내 정보(/api/me)를 앱 전체에 나눠 주기
 */

import { createContext, useEffect, useState } from 'react'
import { initKeycloak } from './keycloak'
import { api } from '../api/client'

export const AuthContext = createContext(null)

let mePromise = null

// 로그인 직후 /api/me를 한 번만 부름 이때 백엔드가 user_account를 만들거나 갱신한다
function loadMe() {
  if (!mePromise) {
    mePromise = initKeycloak()
      .catch(() => {
        throw new Error('로그인 서버(Keycloak)에 연결할 수 없습니다.')
      })
      .then(() => api('/api/me'))
      .then(async (response) => {
        if (response.status === 403) {
          return { status: 'forbidden', user: null }
        }
        if (!response.ok) {
          throw new Error(`내 정보를 불러오지 못했습니다. (${response.status})`)
        }
        const body = await response.json()
        return { status: 'ok', user: body.data }
      })
  }
  return mePromise
}

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState({ status: 'loading', user: null })

  useEffect(() => {
    loadMe()
      .then(setAuth)
      .catch((error) => setAuth({ status: 'error', user: null, message: error.message }))
  }, [])

  if (auth.status === 'loading') {
    return <p>로그인 확인 중...</p>
  }
  if (auth.status === 'error') {
    return (
      <div>
        <p>{auth.message}</p>
        <button onClick={() => window.location.reload()}>다시 시도</button>
      </div>
    )
  }
  return <AuthContext.Provider value={auth}>{children}</AuthContext.Provider>
}