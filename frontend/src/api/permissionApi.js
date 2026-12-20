/*
 * 1220_이관용_API 요청 전 권한 검사 및 403 처리
 */

import { api } from './client'
import {
  accessDeniedMessage,
  checkPermission
} from '../constants/permissions'

export async function permissionApi(
  allowed,
  setMessage,
  path,
  options
) {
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
