import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/suggest':  { target: 'http://localhost:8080', changeOrigin: true },
      '/search':   { target: 'http://localhost:8080', changeOrigin: true },
      '/trending': { target: 'http://localhost:8080', changeOrigin: true },
      '/cache':    { target: 'http://localhost:8080', changeOrigin: true },
    }
  }
})
