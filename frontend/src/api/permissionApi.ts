/*
 * 1220_이관용_API 요청 전 권한 검사 및 403 처리
 * 1221_이관용_typescript로 변경
 */

import type { SetMessage } from '../constants/permissions'
import { api } from './client'
import {
  accessDeniedMessage,
  checkPermission
} from '../constants/permissions'

export async function permissionApi(
  allowed: boolean,
  setMessage: SetMessage,
  path: string,
  options?: RequestInit
): Promise<Response | null> {

  if (!checkPermission(allowed, setMessage)) {
    return null
  }

  const response = await api(path, options)

  if (response.status === 403) {
    setMessage(accessDeniedMessage)
    return null
  }

  return response
}
