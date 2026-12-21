/*
 * 1217_백종민_로그인 후 첫 화면 (지금은 내 정보 확인용)
 * 1221_이관용_typescript로 변경
 */

import { useState } from 'react'
import keycloak from '../../../auth/keycloak'
import { api } from '../../../api/client'
import { useAuth } from '../../../hooks/useAuth'


function tokenExpiry(): string{
    const exp = keycloak.tokenParsed?.exp
    return exp === undefined? '확인할 수 없음' : new Date(exp*1000).toLocaleTimeString()
}

export default function HomePage() {
    const { user } = useAuth()
    const [result, setResult] = useState('')
    const [expiry, setExpiry] = useState(tokenExpiry)

    const recheck = async () => {
        try {
            const response = await api('/api/me')
            setResult(`${new Date().toLocaleTimeString()} 응답 ${response.status}`)
            setExpiry(tokenExpiry())
        } catch (error) {
            setResult(error instanceof Error ? error.message : '내 정보를 확인할 수 없습니다.')
        }
    }


  if (!user) return null

  return (
    <div>
        <h2>홈</h2>
        <table border={1}>
          <tbody>
            <tr><th>사번</th><td>{user.username}</td></tr>
            <tr><th>이름</th><td>{user.name}</td></tr>
            <tr><th>이메일</th><td>{user.email}</td></tr>
            <tr><th>역할</th><td>{user.role}</td></tr>
          </tbody>
        </table>

        <p>
            <button onClick={recheck}>내 정보 다시 확인</button> {result}
        </p>
        <p>
            인천통 이관용한테 맞아 죽기 전 시간 : {expiry}
        </p>
    </div>
  )
}