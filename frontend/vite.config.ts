import vue from '@vitejs/plugin-vue'
import { configDefaults, defineConfig } from 'vitest/config'

const proxy = {
  '/api/v1': {
    target: process.env.QUIZFORGE_API_TARGET ?? 'http://127.0.0.1:8080',
  },
}

export default defineConfig({
  plugins: [vue()],
  server: { proxy },
  preview: { proxy },
  test: {
    environment: 'jsdom',
    exclude: [...configDefaults.exclude, 'e2e/**'],
  },
})
