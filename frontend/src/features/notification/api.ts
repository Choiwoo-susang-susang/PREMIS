/*
 * 1225_백종민_알림 목록, 안 읽은 수, 읽음, 모두 읽음 API 호출 추가
 */

import type { Role } from '../../types/auth'
import type { SetMessage } from '../../constants/permissions'
import { api } from '../../api/client'
import { permissionApi } from '../../api/permissionApi'
import { canMarkNotificationsRead } from '../../constants/permissions'

export interface NotificationItem {
  notificationId: number
  type: string
  title: string
  linkType: string | null
  linkId: number | null
  isRead: boolean
  createdAt: string
}

export interface NotificationPageData {
  content: NotificationItem[]
  page: number
  totalElements: number
  totalPages: number
}

// 알림을 읽으면 이 이름으로 신호를 보내 위쪽 숫자를 다시 세게 한다
export const NOTIFICATIONS_CHANGED = 'notifications-changed'

export async function getNotifications(unreadOnly: boolean, page: number): Promise<NotificationPageData> {
  const filter = unreadOnly ? '&isRead=false' : ''
  return readData(await api(`/api/notifications?page=${page}${filter}`))
}

export async function getUnreadCount(): Promise<number> {
  const data = await readData<{ count: number }>(await api('/api/notifications/unread-count'))
  return data.count
}

export function readNotification(role: Role, setMessage: SetMessage, id: number): Promise<boolean> {
  return patch(role, setMessage, `/api/notifications/${id}/read`)
}

export function readAllNotifications(role: Role, setMessage: SetMessage): Promise<boolean> {
  return patch(role, setMessage, '/api/notifications/read-all')
}

// 바뀌었으면 true. 권한이 없으면 permissionApi가 안내 문구를 띄우고 false가 된다
async function patch(role: Role, setMessage: SetMessage, path: string): Promise<boolean> {
  const response = await permissionApi(canMarkNotificationsRead(role), setMessage, path, { method: 'PATCH' })

  if (response === null) return false

  await readData(response)
  window.dispatchEvent(new Event(NOTIFICATIONS_CHANGED))
  return true
}

// 백엔드 공통 응답에서 data만 꺼낸다. 실패면 백엔드가 준 안내 문구로 오류를 낸다
async function readData<T>(response: Response): Promise<T> {
  const body: { data: T, message: string | null } = await response.json()

  if (!response.ok) {
    throw new Error(body.message ?? '요청을 처리하지 못했습니다.')
  }

  return body.data
}