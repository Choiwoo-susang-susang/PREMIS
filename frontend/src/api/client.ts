/*
 * 1217_백종민_백엔드 API 공통 호출 (토큰 붙이기)
 * 1221_이관용_typescript로 변경
 * 1221_백종민_토큰 만료전 재발급
 */


import keycloak from '../auth/keycloak'

const API_URL =
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080'

async function goLogin(): Promise<never> {
  await keycloak.login({ redirectUri: window.location.href})
  throw new Error('로그인이 필요합니다.')
}


// 모든 백엔드 호출은 이 함수를 쓴다. 
// 예: api('/api/me'), api('/api/buildings', { method: 'POST', body: JSON.stringify(data) })
export async function api(
  path: string,
  options: RequestInit = {}
): Promise<Response> {

  try {
    await keycloak.updateToken(30)
  } catch{
    return goLogin()
  }

  const headers = new Headers(options.headers)

  headers.set('Authorization', `Bearer ${keycloak.token}`)

  if (typeof options.body === 'string') {
    headers.set('Content-Type', 'application/json')
  }

  let response

  try {
    response = await fetch(API_URL + path, {
      ...options,
      headers
    })
  } catch {
    throw new Error('백엔드 서버에 연결할 수 없습니다.')
  }

  if (response.status === 401) {
    return goLogin()
  }

  return response
}
