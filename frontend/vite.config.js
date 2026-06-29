import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// 프론트(:5173)의 /api 호출을 Spring 백엔드(:8080)로 프록시한다.
// 이렇게 하면 동일 오리진이 되어 CORS/SSE 문제 없이 동작한다.
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
