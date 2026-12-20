
/*
 * 1217_백종민_index.html의 root에 React 앱 붙이기
 */


import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import App from './App'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <App />
  </StrictMode>,
)