/*
 * 1217_백종민_모든 화면 공통 틀 (위쪽에 이름·역할·로그아웃)
 * 1220_이관용_사이드 메뉴바 추가
 */


import { Outlet } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import Sidebar from './Sidebar'


export default function Layout() {
  const { user } = useAuth()

  return (
    <div>
      <header>
        <strong>PREMIS</strong> | {user.name} ({user.role})
      </header>
      <hr />
      <Sidebar role={user.role} />
      <main>
        <Outlet />
      </main>
    </div>
  )
}