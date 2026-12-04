import { randomUUID } from 'node:crypto'
import { mkdtemp, rm } from 'node:fs/promises'
import { tmpdir } from 'node:os'
import { join } from 'node:path'

import { chromium, expect, test, type Page } from '@playwright/test'

const password = 'QuizForge test password 😀'
const account = () => 'Browser_' + randomUUID().replaceAll('-', '').slice(0, 16)
const welcome = (page: Page, username: string) =>
  page.getByRole('heading', { name: '你好，' + username })

async function fillRegistration(
  page: Page,
  username: string,
  confirmation = password,
) {
  await page.goto('/register')
  await page.getByLabel('用户名').fill(username)
  await page.getByLabel('密码', { exact: true }).fill(password)
  await page.getByLabel('确认密码').fill(confirmation)
}

async function register(page: Page, username: string) {
  await fillRegistration(page, username)
  await page.getByRole('button', { name: '注册', exact: true }).click()
  await expect(page.getByRole('status')).toHaveText('注册成功，请登录')
}

async function login(page: Page, username: string) {
  await page.goto('/login')
  await page.getByLabel('用户名').fill(username.toLowerCase())
  await page.getByLabel('密码', { exact: true }).fill(password)
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(welcome(page, username)).toBeVisible()
}

test('注册、刷新、退出当前会话并保留其他设备登录', async ({
  page,
  browser,
}) => {
  const username = account()
  await page.goto('/')
  await expect(page).toHaveURL(/\/login$/)

  await fillRegistration(page, username, password + 'x')
  await page.getByRole('button', { name: '注册', exact: true }).click()
  await expect(page.getByText('两次输入的密码不一致')).toBeVisible()

  await register(page, username)
  await expect(page.getByLabel('用户名')).toHaveValue(username)
  await expect(page.getByLabel('密码', { exact: true })).toHaveValue('')

  await fillRegistration(page, username.toLowerCase())
  await page.getByRole('button', { name: '注册', exact: true }).click()
  await expect(page.getByText('该用户名已被使用，请换一个')).toBeVisible()

  await login(page, username)
  const marker = () =>
    page.evaluate(() => localStorage.getItem('quizforge.auth.expiresAt'))
  const expiry = await marker()
  await page.reload()
  await expect(welcome(page, username)).toBeVisible()
  expect(await marker()).toBe(expiry)
  await page.goto('/register')
  await expect(page).toHaveURL(/\/$/)

  const tab = await page.context().newPage()
  const independent = await browser.newContext()
  try {
    await tab.goto('/')
    await expect(welcome(tab, username)).toBeVisible()
    const otherPage = await independent.newPage()
    await login(otherPage, username)
    await page.getByRole('button', { name: '退出登录' }).click()
    await expect(page).toHaveURL(/\/login$/)
    await tab.reload()
    await expect(tab).toHaveURL(/\/login$/)
    await otherPage.reload()
    await expect(welcome(otherPage, username)).toBeVisible()
  } finally {
    await independent.close()
  }
})

test('会话恢复和退出遇到断网时允许重试', async ({ page }) => {
  const username = account()
  await register(page, username)
  await login(page, username)
  const session = '**/api/v1/auth/session'
  const logout = '**/api/v1/auth/logout'

  await page.route(session, (route) => route.abort())
  await page.reload()
  await expect(page.getByRole('alert')).toHaveText(
    '暂时无法检查登录状态，请重试',
  )
  await page.unroute(session)
  await page.getByRole('button', { name: '重试', exact: true }).click()
  await expect(welcome(page, username)).toBeVisible()

  await page.route(logout, (route) => route.abort())
  await page.getByRole('button', { name: '退出登录' }).click()
  await expect(page.getByRole('alert')).toHaveText('退出未确认，请重试')
  await page.unroute(logout)
  await page.getByRole('button', { name: '检查登录状态' }).click()
  await expect(page.getByRole('alert')).toHaveCount(0)

  await page.route(logout, async (route) => {
    const response = await route.fetch()
    expect(response.status()).toBe(204)
    await route.abort()
  })
  await page.getByRole('button', { name: '退出登录' }).click()
  await expect(page.getByRole('alert')).toHaveText('退出未确认，请重试')
  await page.unroute(logout)
  await page.getByRole('button', { name: '检查登录状态' }).click()
  await expect(page).toHaveURL(/\/login$/)
})

test('浏览器清除过期 Cookie 后显示到期提示', async ({ page }) => {
  await page.goto('/login')
  await expect(page.getByLabel('用户名')).toBeVisible()
  await page.evaluate(() => {
    localStorage.setItem('quizforge.auth.expiresAt', '2000-01-01T00:00:00Z')
  })
  await page.context().clearCookies()
  await page.goto('/')
  await expect(page.getByRole('status')).toHaveText('登录已过期，请重新登录')
  await expect(page).toHaveURL(/\/login$/)
})

test('关闭 Chromium 后用同一浏览器配置重新打开，登录仍有效', async ({
  baseURL,
}) => {
  const profile = await mkdtemp(join(tmpdir(), 'quizforge-auth-browser-'))
  const username = account()
  try {
    const first = await chromium.launchPersistentContext(profile, { baseURL })
    try {
      const page = await first.newPage()
      await register(page, username)
      await login(page, username)
    } finally {
      await first.close()
    }

    const reopened = await chromium.launchPersistentContext(profile, {
      baseURL,
    })
    try {
      const page = await reopened.newPage()
      await page.goto('/')
      await expect(welcome(page, username)).toBeVisible()
    } finally {
      await reopened.close()
    }
  } finally {
    await rm(profile, { recursive: true, force: true })
  }
})
