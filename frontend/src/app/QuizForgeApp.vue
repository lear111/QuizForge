<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'

import AuthForm from '../features/auth/AuthForm.vue'
import {
  login,
  logout,
  querySession,
  register,
  type AuthError,
  type Identity,
} from '../features/auth/auth-api'

const route = useRoute()
const router = useRouter()
const mode = computed(() => (route.name === 'register' ? 'register' : 'login'))
const username = ref('')
const identity = ref<Identity | null>(null)
const sessionState = ref<'checking' | 'ready' | 'unavailable'>('checking')
const busy = ref(false)
const errors = ref<Record<string, string>>({})
const notice = ref('')
const message = ref('')
const logoutUnconfirmed = ref(false)
let csrfToken: string | null = null

const EXPIRY_MARKER = 'quizforge.auth.expiresAt'
const EXPIRED = '登录已过期，请重新登录'
const fieldMessages: Record<string, Record<string, string>> = {
  username: {
    REQUIRED: '请输入用户名',
    FORMAT: '用户名只允许英文字母、数字和下划线',
    LENGTH: '用户名长度须为 3–32 个字符',
  },
  password: {
    REQUIRED: '请输入密码',
    LENGTH: '密码长度须为 15–128 个字符',
    INVALID_CHARACTER: '密码含无效字符',
  },
  confirmPassword: {
    REQUIRED: '请再次输入密码',
    MISMATCH: '两次输入的密码不一致',
  },
}

function readExpiryMarker() {
  try {
    return globalThis.localStorage.getItem(EXPIRY_MARKER)
  } catch {
    return null
  }
}

function saveExpiryMarker(expiresAt: string | null) {
  try {
    if (expiresAt) {
      globalThis.localStorage.setItem(EXPIRY_MARKER, expiresAt)
    } else {
      globalThis.localStorage.removeItem(EXPIRY_MARKER)
    }
  } catch {
    // The marker only informs the expiry message. The server confirms identity.
  }
}

async function enforceRoute() {
  if (sessionState.value !== 'ready') return
  if (identity.value && route.name !== 'home') {
    await router.replace('/')
  } else if (!identity.value && route.name === 'home') {
    await router.replace('/login')
  }
}

async function restoreSession() {
  sessionState.value = 'checking'
  csrfToken = null
  try {
    const session = await querySession()
    csrfToken = session.csrfToken
    if (session.kind === 'authenticated') {
      identity.value = session.identity
      saveExpiryMarker(session.identity.expiresAt)
    } else {
      identity.value = null
      const expiry = readExpiryMarker()
      if (
        session.error.code === 'SESSION_EXPIRED' ||
        (expiry && Date.parse(expiry) <= Date.parse(session.error.serverTime))
      ) {
        notice.value = EXPIRED
      }
      saveExpiryMarker(null)
    }
    sessionState.value = 'ready'
    await enforceRoute()
  } catch {
    sessionState.value = 'unavailable'
  }
}

function onWindowFocus() {
  if (identity.value && !busy.value && sessionState.value === 'ready')
    void restoreSession()
}

onMounted(() => {
  globalThis.addEventListener('focus', onWindowFocus)
  void restoreSession()
})
onUnmounted(() => globalThis.removeEventListener('focus', onWindowFocus))

watch(
  () => route.name,
  () => {
    errors.value = {}
    message.value = ''
    void enforceRoute()
  },
)

function handleAuthError(payload: unknown, retryAfter?: number) {
  const error =
    payload && typeof payload === 'object' && 'code' in payload
      ? (payload as AuthError)
      : undefined
  switch (error?.code) {
    case 'USERNAME_TAKEN':
      errors.value = { username: '该用户名已被使用，请换一个' }
      break
    case 'BAD_CREDENTIALS':
      message.value = '用户名或密码错误'
      break
    case 'VALIDATION_FAILED':
      errors.value = Object.fromEntries(
        Object.entries(error.fields ?? {}).map(([field, code]) => [
          field,
          fieldMessages[field]?.[code] ?? '请检查输入',
        ]),
      )
      if (Object.keys(errors.value).length === 0)
        message.value = '请检查输入后重试'
      break
    case 'RATE_LIMITED':
      message.value = retryAfter
        ? `操作过于频繁，请在 ${retryAfter} 秒后重试`
        : '操作过于频繁，请稍后重试'
      break
    default:
      message.value = '暂时无法完成操作，请重试'
  }
}

async function submit(password: string, confirmPassword: string) {
  if (busy.value || !csrfToken) return
  busy.value = true
  errors.value = {}
  notice.value = ''
  message.value = ''
  try {
    const fields = { username: username.value, password }
    const response =
      mode.value === 'register'
        ? await register({ ...fields, confirmPassword }, csrfToken)
        : await login(fields, csrfToken)

    if (
      response.status === 201 &&
      response.data &&
      'username' in response.data
    ) {
      username.value = response.data.username
      await router.replace('/login')
      notice.value = '注册成功，请登录'
    } else if (response.status === 200) {
      username.value = ''
      await restoreSession()
    } else {
      const data = response.data
      if (data && typeof data === 'object' && 'code' in data) {
        if (
          data.code === 'ALREADY_AUTHENTICATED' ||
          data.code === 'CSRF_INVALID'
        ) {
          await restoreSession()
          if (sessionState.value === 'ready' && !identity.value) {
            message.value = '会话已更新，请重新提交'
          }
          return
        }
      }
      handleAuthError(
        data,
        Number(response.headers['retry-after']) || undefined,
      )
    }
  } catch {
    message.value = '暂时无法完成操作，请重试'
  } finally {
    busy.value = false
  }
}

async function confirmSession() {
  await restoreSession()
  if (sessionState.value === 'ready') {
    logoutUnconfirmed.value = false
    message.value = ''
  }
}

async function signOut() {
  if (busy.value) return
  busy.value = true
  message.value = ''
  try {
    if (!csrfToken) await restoreSession()
    if (sessionState.value === 'ready' && !identity.value) {
      logoutUnconfirmed.value = false
      return
    }
    if (!csrfToken || (await logout(csrfToken)).status !== 204) {
      throw new Error('Logout unconfirmed')
    }
    saveExpiryMarker(null)
    identity.value = null
    csrfToken = null
    logoutUnconfirmed.value = false
    await restoreSession()
  } catch {
    csrfToken = null
    logoutUnconfirmed.value = true
    message.value = '退出未确认，请重试'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main>
    <div class="workspace">
      <header class="brand">QuizForge</header>
      <section
        v-if="sessionState === 'checking'"
        class="auth-panel"
        aria-busy="true"
      >
        <p role="status">正在检查登录状态…</p>
      </section>
      <section v-else-if="sessionState === 'unavailable'" class="auth-panel">
        <p role="alert">暂时无法检查登录状态，请重试</p>
        <button class="primary" type="button" @click="confirmSession">
          重试
        </button>
      </section>
      <section
        v-else-if="identity"
        class="auth-panel"
        aria-labelledby="home-title"
      >
        <h1 id="home-title">你好，{{ identity.username }}</h1>
        <p v-if="message" class="message error" role="alert">{{ message }}</p>
        <button class="primary" type="button" :disabled="busy" @click="signOut">
          退出登录
        </button>
        <button
          v-if="logoutUnconfirmed"
          class="secondary"
          type="button"
          @click="confirmSession"
        >
          检查登录状态
        </button>
      </section>
      <AuthForm
        v-else
        v-model:username="username"
        :mode="mode"
        :busy="busy"
        :errors="errors"
        :message="message"
        :notice="notice"
        @submit="submit"
      />
    </div>
  </main>
</template>

<style>
:root {
  font-family: system-ui, sans-serif;
  color: #193632;
  background: #f3f6f1;
}
body {
  margin: 0;
}
main {
  min-height: 100dvh;
  display: grid;
  align-items: center;
  padding: clamp(1rem, 5vw, 3rem);
  box-sizing: border-box;
}
.workspace {
  width: min(100%, 27rem);
  margin-inline: auto;
}
.brand {
  margin-block-end: 0.75rem;
  font-weight: 750;
  letter-spacing: -0.025em;
}
.auth-panel {
  background: #fff;
  border: 1px solid #d6e4da;
  border-radius: 1rem;
  padding: clamp(1rem, 5vw, 2rem);
}
h1 {
  margin: 0 0 1.25rem;
  line-height: 1.25;
}
form,
.field {
  display: grid;
  gap: 0.5rem;
}
form {
  gap: 1.1rem;
}
label {
  font-weight: 650;
}
input,
button {
  box-sizing: border-box;
  min-height: 2.75rem;
  border: 1px solid #839b8e;
  border-radius: 0.45rem;
  padding: 0.5rem 0.7rem;
  font: inherit;
}
input {
  width: 100%;
  min-width: 0;
}
.password-line {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 0.5rem;
}
button {
  cursor: pointer;
}
button:disabled {
  cursor: wait;
  opacity: 0.72;
}
.primary {
  color: #fff;
  background: #1f5c48;
  border-color: #1f5c48;
  font-weight: 650;
}
.secondary {
  color: #285747;
  background: #fff;
}
:focus-visible {
  outline: 3px solid #28664c;
  outline-offset: 2px;
}
.message {
  padding: 0.65rem;
  border-radius: 0.45rem;
}
.notice {
  background: #e9f3e9;
}
.error,
.field-error {
  color: #962b26;
}
.error {
  background: #fff1ef;
}
.field-error {
  margin: 0;
}
.switch {
  margin: 1.15rem 0 0;
}
.switch a {
  color: #20594b;
}
</style>
