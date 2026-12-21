/*
 * 1220_이관용_건물 목록 리스트에 [건물 등록]버튼 구현 (역할별 접근 제한 안내 메시지 테스트용)
 * 1221_이관용_typescript로 변경
 */

import { useState } from 'react'
import { useAuth } from '../../../hooks/useAuth'
import {
  canManageBuilding,
  checkPermission
} from '../../../constants/permissions'



export default function BuildingListPage() {
  const { user } = useAuth()
  const [message, setMessage] = useState('')

  if (!user) return null

  const role = user.role

  function handleRegister() {
    const allowed = canManageBuilding(role)

    if (!checkPermission(allowed, setMessage)) {
      return
    }

    setMessage('건물 등록 화면 구현 이전임')
  }

  return (
    <>
      <h2>건물·호실</h2>
      <button type="button" onClick={handleRegister}>
        건물 등록
      </button>
      {message && <p role="status">{message}</p>}
    </>
  )
}