/*
 * 1225_백종민_알림 목록을 보여 주고 누르면 열어 주는 컴포넌트 추가
 */

import type { NotificationItem } from '../api'

interface NotificationListProps {
  items: NotificationItem[]
  onOpen: (item: NotificationItem) => void
}

export default function NotificationList({ items, onOpen }: NotificationListProps) {
  if (items.length === 0) {
    return <p>알림이 없습니다.</p>
  }

  return (
    <ul>
      {items.map((item) => (
        <li key={item.notificationId}>
          {item.isRead ? '읽음' : <strong>안 읽음</strong>}{' '}
          <button type="button" onClick={() => onOpen(item)}>{item.title}</button>{' '}
          {new Date(item.createdAt).toLocaleString()}
        </li>
      ))}
    </ul>
  )
}