import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Слухати на 0.0.0.0 — потрібно для cloudflared-тунелю dev-s.
    host: true,
    allowedHosts: ['dev-s.zoshyt.in.ua'],
    // У dev сторінку віддає Vite, а app (Scala, ember) живе на :8080 — проксі, щоб
    // фронт ходив на той самий origin, як і в prod за Caddy.
    proxy: {
      '/api': 'http://localhost:8080',
      '/health': 'http://localhost:8080',
    },
  },
})
