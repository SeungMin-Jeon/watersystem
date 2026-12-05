import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.tsx'
import { texts } from './texts'

// 브라우저 탭 제목도 문구 파일에서 가져온다 (index.html 에는 문구를 적지 않는다)
document.title = texts.appTitle()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)
