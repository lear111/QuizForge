import axios from 'axios'

export interface Identity {
  username: string
  expiresAt: string
  serverTime: string
}

export interface AuthError {
  code: string
  serverTime: string
  fields?: Record<string, string>
}

export interface Credentials {
  username: string
  password: string
}

const api = axios.create({
  baseURL: '/api/v1/auth',
  timeout: 10000,
  validateStatus: () => true,
})

export async function querySession() {
  const response = await api.get<Identity | AuthError>('/session')
  const data = response.data
  const header = response.headers['x-csrf-token']
  const csrfToken = typeof header === 'string' ? header : null
  if (csrfToken && response.status === 200 && data && 'username' in data) {
    return { kind: 'authenticated' as const, csrfToken, identity: data }
  }
  if (csrfToken && response.status === 401 && data && 'code' in data) {
    return { kind: 'guest' as const, csrfToken, error: data }
  }
  throw new Error('Session status unavailable')
}

export async function register(
  fields: Credentials & { confirmPassword: string },
  csrfToken: string,
) {
  return api.post<{ username: string } | AuthError>('/register', fields, {
    headers: { 'X-CSRF-Token': csrfToken },
  })
}

export async function login(fields: Credentials, csrfToken: string) {
  return api.post<Identity | AuthError>('/login', fields, {
    headers: { 'X-CSRF-Token': csrfToken },
  })
}

export function logout(csrfToken: string) {
  return api.post('/logout', undefined, {
    headers: { 'X-CSRF-Token': csrfToken },
  })
}
