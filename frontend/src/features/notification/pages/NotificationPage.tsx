/*
 * 1225_백종민_받은 알림을 보고 읽는 알림 화면 추가
 * 1230_백종민_결재 알림을 누르면 그 결재의 상세 화면으로 가는 기능 추가
 */

import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import type { NotificationItem, NotificationPageData } from '../api'
import { useAuth } from '../../../hooks/useAuth'
import { getNotifications, readAllNotifications, readNotification } from '../api'
import NotificationList from '../components/NotificationList'

// 알림을 누르면 갈 주소
function linkPath(item: NotificationItem): string | null {
  return item.linkType === 'APPROVAL' ? `/approvals/${item.linkId}` : null
}

export default function NotificationPage() {
  const { user } = useAuth()
  const navigate = useNavigate()
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [page, setPage] = useState(0)
  const [reload, setReload] = useState(0)
  const [list, setList] = useState<NotificationPageData | null>(null)
  const [message, setMessage] = useState('')

  // 조건·쪽이 바뀌거나 reload가 커지면 다시 부른다. 늦게 온 이전 응답은 버린다
  useEffect(() => {
    let active = true

    getNotifications(unreadOnly, page)
      .then((data) => {
        if (!active) return
        setList(data)
        setMessage('')
      })
      .catch((error: Error) => { if (active) setMessage(error.message) })

    return () => { active = false }
  }, [unreadOnly, page, reload])

  if (!user) return null

  const role = user.role

  function showList(nextUnreadOnly: boolean) {
    setUnreadOnly(nextUnreadOnly)
    refresh()
  }

  function refresh() {
    setPage(0)
    setReload((count) => count + 1)
  }

  // 실패하면 안내 문구를 띄우고 false를 준다
  async function run(work: () => Promise<boolean>): Promise<boolean> {
    setMessage('')
    try {
      return await work()
    } catch (error) {
      setMessage(error instanceof Error ? error.message : '요청을 처리하지 못했습니다.')
      return false
    }
  }

  // 안 읽은 알림이면 읽음으로 바꾼 뒤 해당 화면으로 간다
  async function open(item: NotificationItem) {
    if (!item.isRead && !await run(() => readNotification(role, setMessage, item.notificationId))) {
      return
    }

    const path = linkPath(item)
    if (path) {
      navigate(path)
    } else {
      refresh()
    }
  }

  async function readAll() {
    if (await run(() => readAllNotifications(role, setMessage))) {
      refresh()
    }
  }

  return (
    <>
      <h2>알림</h2>
      <button type="button" disabled={!unreadOnly} onClick={() => showList(false)}>전체</button>
      <button type="button" disabled={unreadOnly} onClick={() => showList(true)}>안 읽음</button>
      <button type="button" onClick={readAll}>모두 읽음</button>
      {message && <p role="status">{message}</p>}
      {list && (
        <>
          <NotificationList items={list.content} onOpen={open} />
          <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>이전</button>
          {' '}{page + 1} / {Math.max(list.totalPages, 1)}{' '}
          <button type="button" disabled={page + 1 >= list.totalPages} onClick={() => setPage(page + 1)}>다음</button>
        </>
      )}
    </>
  )
}