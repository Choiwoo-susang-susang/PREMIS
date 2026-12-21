/*
 * 1217_백종민_로그인 후 첫 화면 (지금은 내 정보 확인용)
 * 1221_이관용_typescript로 변경
 */

import { useAuth } from '../../../hooks/useAuth'

export default function HomePage() {
  const { user } = useAuth()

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
    </div>
  )
}