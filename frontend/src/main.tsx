/*
 * 1217_백종민_index.html의 root에 React 앱 붙이기
 * 1221_이관용_typescript로 변경
 */


import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App'

const root = document.getElementById('root')

if (!root) {
  throw new Error('root 요소를 찾을 수 없습니다.')
}

createRoot(root).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
