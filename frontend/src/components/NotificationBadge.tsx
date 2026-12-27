/*
 * 1225_백종민_화면 위쪽에 안 읽은 알림 수를 보여 주는 링크 추가
 */

import { useEffect, useState } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { getUnreadCount, NOTIFICATIONS_CHANGED } from '../features/notification/api'

export default function NotificationBadge() {
  const { pathname } = useLocation()
  const [count, setCount] = useState<number | null>(null)

  // 화면을 옮길 때와 알림을 읽었을 때 다시 센다. 실패하면 마지막 숫자를 그대로 둔다
  useEffect(() => {
    let active = true
    const load = () => {
      getUnreadCount()
        .then((unread) => { if (active) setCount(unread) })
        .catch((error) => console.error('안 읽은 알림 수를 불러오지 못했습니다.', error))
    }

    load()
    window.addEventListener(NOTIFICATIONS_CHANGED, load)

    return () => {
      active = false
      window.removeEventListener(NOTIFICATIONS_CHANGED, load)
    }
  }, [pathname])

  return <Link to="/notifications">알림{count === null ? '' : ` ${count}`}</Link>
}