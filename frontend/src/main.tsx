import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter } from 'react-router'
import './index.css'
import App from './App.tsx'
import { texts } from './texts'

// 브라우저 탭 제목도 문구 파일에서 가져온다 (index.html 에는 문구를 적지 않는다)
document.title = texts.appTitle()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    {/* 페이지마다 주소를 둔다 (/login, /password …). 브라우저의 주소와 뒤로 가기를 그대로 쓴다 */}
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
)
