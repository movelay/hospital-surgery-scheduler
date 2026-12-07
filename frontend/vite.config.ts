import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const apiPort = process.env.SERVER_PORT || '8080'
const apiTarget = `http://127.0.0.1:${apiPort}`

export default defineConfig({
  plugins: [vue()],
  server: {
    host: process.env.BED_WEB_HOST || '127.0.0.1',
    port: Number(process.env.BED_WEB_PORT || 5173),
    proxy: {
      '/api': { target: apiTarget, changeOrigin: true },
      '/ws': { target: apiTarget.replace(/^http/, 'ws'), ws: true, changeOrigin: true },
      '/swagger-ui': { target: apiTarget, changeOrigin: true },
      '/v3': { target: apiTarget, changeOrigin: true }
    }
  },
  build: {
    sourcemap: false
  }
})
