/*
 * 1217_백종민_모든 화면 공통 틀 (위쪽에 이름·역할·로그아웃)
 * 1220_이관용_사이드 메뉴바 추가
 * 1221_이관용_typescript로 변경
 * 1221_백종민_로그아웃버튼 추가
 * 1225_백종민_위쪽에 안읽은 알림 수 추가(업무 역할만)
 */


import { Outlet } from 'react-router-dom'
import { businessRoles } from '../constants/permissions'
import { useAuth } from '../hooks/useAuth'
import Sidebar from './Sidebar'
import NotificationBadge from './NotificationBadge'

export default function Layout() {
  const { user, logout } = useAuth()

  if (!user) return null

  return (
    <div>
      <header>
        <strong>PREMIS</strong> | {user.name} ({user.role}){' '}
        {businessRoles.includes(user.role) && <NotificationBadge />}{' '}
        <button onClick={logout}>로그아웃</button>{}
      </header>
      <hr />
      <Sidebar role={user.role} />
      <main>
        <Outlet />
      </main>
    </div>
  )
}