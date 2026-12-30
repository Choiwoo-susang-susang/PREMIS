/*
 * 1217_백종민_화면 주소 목록 (로그인한 사람만, 공통 틀 안에서)
 * 1220_이관용_역할별러 주소 목록이 나타나도록 수정
 * 1221_이관용_typescript로 변경
 * 1226_백종민_알림주소에 알림 화면 연결
 * 1230_백종민_결재함 주소에 결재함 화면 연결
 * 1230_백종민_결재 상세 주소에 결재 상세 화면 연결
 */


import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from '../components/Layout'
import ProtectedRoute from './ProtectedRoute'
import HomePage from '../features/home/pages/HomePage'
import { useAuth } from '../hooks/useAuth'
import { allRoles, businessRoles } from '../constants/permissions'
import BuildingListPage from '../features/building/pages/BuildingListPage'
import NotificationPage from '../features/notification/pages/NotificationPage'
import JournalListPage from '../features/accounting/pages/JournalListPage'
import ApprovalListPage from '../features/approval/pages/ApprovalListPage'
import ApprovalDetailPage from '../features/approval/pages/ApprovalDetailPage'



function StartPage() {
  const { user } = useAuth()

  if (!user) return null

  return user.role === 'ADMIN'
    ? <Navigate to="/admin" replace />
    : <HomePage />
}


export default function AppRoutes() {
  return (
    <Routes>

      {/* 공통 접근 */}
      <Route
        element={
          <ProtectedRoute roles={allRoles}>
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/" element={<StartPage />} />
        <Route path="/migration" element={<h2>데이터 이관</h2>} />
      </Route>

      {/* 업무 역할 접근 */}
      <Route
        element={
          <ProtectedRoute roles={businessRoles}>
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/buildings" element={<BuildingListPage />} />
        <Route path="/tenants" element={<h2>임차인</h2>} />
        <Route path="/contracts" element={<h2>계약</h2>} />
        <Route path="/approvals" element={<ApprovalListPage />} />
        <Route path="/approvals/:approvalId" element={<ApprovalDetailPage />} />
        <Route path="/invoices" element={<h2>청구 내역</h2>} />
        <Route path="/payments" element={<h2>입금 처리</h2>} />
        <Route path="/receivables" element={<h2>미수 현황</h2>} />
        <Route path="/expenses" element={<h2>운영비</h2>} />
        <Route path="/journals" element={<JournalListPage />} />
        <Route path="/monthly-closing" element={<h2>월마감</h2>} />
        <Route path="/noi" element={<h2>NOI 변동 원인</h2>} />
        <Route path="/noi/forecast" element={<h2>NOI 전망</h2>} />
        <Route path="/reports" element={<h2>월간 보고서</h2>} />
        <Route path="/dashboard" element={<h2>경영 대시보드</h2>} />
        <Route path="/notifications" element={<NotificationPage />} /> 
      </Route>

      {/* 관리자 접근 */}
      <Route
        element={
          <ProtectedRoute roles={['ADMIN']}>
            <Layout />
          </ProtectedRoute>
        }
      >
        <Route path="/admin" element={<h2>관리자 홈</h2>} />
        <Route path="/admin/users" element={<h2>사용자·계정</h2>} />
        <Route path="/admin/batches" element={<h2>배치 실행</h2>} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />

    </Routes>
  )
}