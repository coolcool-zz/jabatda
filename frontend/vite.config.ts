import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // 개발 서버에서 `/api` 요청을 로컬 백엔드(./gradlew bootRun)로 넘긴다.
    // 운영에서는 웹 서버(Caddy)가 같은 일을 하므로, 화면은 어디서든 `/api` 상대 경로만 쓴다.
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
