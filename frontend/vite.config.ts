import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    // 개발 중에는 브라우저가 /api 로 보내는 요청을 Spring Boot(8080)로 전달한다.
    // 화면(5173)과 서버(8080)의 주소가 달라 생기는 CORS 문제를 개발 중에 피하기 위함이다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
