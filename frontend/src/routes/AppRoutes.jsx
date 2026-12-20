/*
 * 1217_백종민_화면 주소 목록 (로그인한 사람만, 공통 틀 안에서)
 */


import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from '../components/Layout'
import ProtectedRoute from './ProtectedRoute'
import HomePage from '../features/home/pages/HomePage'

export default function AppRoutes() {
  return (
    <Routes>
      <Route element={<ProtectedRoute><Layout /></ProtectedRoute>}>
        <Route path="/" element={<HomePage />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  )
}