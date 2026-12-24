/*
 * 1220_이관용_비지니스 역할과 시스템관리자 메뉴바 구현
 * 1221_이관용_typescript로 변경
 */

import type { Menu } from '../types/menu'

const migrationMenu: Menu = {
  label: '데이터 이관',
  path: '/migration'
}


export const businessMenus: Menu[] = [
  { label: '홈', path: '/' },
  {
    label: '업무',
    children: [
      {
        label: '임대관리',
        children: [
          { label: '건물·호실', path: '/buildings' },
          { label: '임차인', path: '/tenants' },
          { label: '계약', path: '/contracts' },
        ],
      },
      {
        label: '결재',
        children: [
          { label: '결재함', path: '/approvals' },
        ],
      },
      {
        label: '청구·수납',
        children: [
          { label: '청구 내역', path: '/invoices' },
          { label: '입금 처리', path: '/payments' },
          { label: '미수 현황', path: '/receivables' },
        ],
      },
      {
        label: '회계',
        children: [
          { label: '운영비', path: '/expenses' },
          { label: '전표', path: '/journals' },
          { label: '월마감', path: '/monthly-closing' },
        ],
      },
      migrationMenu,
    ],
  },
  {
    label: '분석',
    children: [
      { label: 'NOI 변동 원인', path: '/noi' },
      { label: 'NOI 전망', path: '/noi/forecast' },
      { label: '월간 보고서', path: '/reports' },
      { label: '경영 대시보드', path: '/dashboard' },
    ],
  },
  { label: '알림', path: '/notifications' },
]

export const adminMenus: Menu[] = [
  { label: '관리자 홈', path: '/admin' },
  { label: '사용자·계정', path: '/admin/users' },
  { label: '배치 실행', path: '/admin/batches' },
  migrationMenu,
]
