import { flushPromises, mount } from '@vue/test-utils'
import { expect, test, vi } from 'vitest'
import { createMemoryHistory, createRouter } from 'vue-router'

import QuizForgeApp from './QuizForgeApp.vue'
import { querySession } from '../features/auth/auth-api'

vi.mock('../features/auth/auth-api', () => ({ querySession: vi.fn() }))

test('a visitor is redirected to login after the server confirms the session', async () => {
  vi.mocked(querySession).mockResolvedValue({
    kind: 'guest',
    csrfToken: 'mock-token',
    error: { code: 'AUTH_REQUIRED', serverTime: '2026-01-01T12:00:00Z' },
  })
  const shell = { template: '<div />' }
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', name: 'home', component: shell },
      { path: '/login', name: 'login', component: shell },
      { path: '/register', name: 'register', component: shell },
    ],
  })
  await router.push('/')
  const app = mount(QuizForgeApp, { global: { plugins: [router] } })
  expect(app.get('[role="status"]').text()).toBe('正在检查登录状态…')
  await flushPromises()
  expect(router.currentRoute.value.path).toBe('/login')
  expect(app.get('h1').text()).toBe('登录 QuizForge')
  app.unmount()
})
