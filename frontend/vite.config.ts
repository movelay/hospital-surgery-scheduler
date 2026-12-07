import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  server: {
    host: '127.0.0.1',
    port: 5173,
    proxy: {
      '/api': { target: 'http://127.0.0.1:8080', changeOrigin: true },
      '/ws': { target: 'ws://127.0.0.1:8080', ws: true, changeOrigin: true },
      '/swagger-ui': { target: 'http://127.0.0.1:8080', changeOrigin: true },
      '/v3': { target: 'http://127.0.0.1:8080', changeOrigin: true }
    }
  },
  build: {
    sourcemap: false
  }
})
