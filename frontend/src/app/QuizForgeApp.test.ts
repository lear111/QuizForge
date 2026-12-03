import { mount } from '@vue/test-utils'
import { expect, test } from 'vitest'
import QuizForgeApp from './QuizForgeApp.vue'

test('renders the QuizForge name and initialization status', () => {
  const app = mount(QuizForgeApp)

  expect(app.get('main h1').text()).toBe('QuizForge')
  expect(app.get('main p').text()).toBe('项目处于初始化阶段。')
})
