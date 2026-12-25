import { defineConfig } from 'vite'
import uni from '@dcloudio/vite-plugin-uni'
// https://vitejs.dev/config/
export default defineConfig({
  plugins: [
    uni(),
  ],
  server: {
    // H5 调试用：/api（含 /api/v1/...）代理到本地 BootFather 后端 8080
    proxy: {
      '/api': 'http://localhost:8080',
    },
  },
})
