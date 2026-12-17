/*
 * 1217_백종민_모든 화면 공통 틀 (위쪽에 이름·역할·로그아웃)
 */


import { Outlet } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'

export default function Layout() {
  const { user } = useAuth()

  return (
    <div>
      <header>
        <strong>PREMIS</strong> | {user.name} ({user.role})
      </header>
      <hr />
      <main>
        <Outlet />
      </main>
    </div>
  )
}