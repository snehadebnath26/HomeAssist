import axios from 'axios'
import { SESSION_KEY } from '../contexts/auth.js'

export const AUTH_SESSION_EXPIRED_EVENT = 'homeassist:auth-session-expired'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
  headers: {
    Accept: 'application/json',
  },
})

api.interceptors.request.use((config) => {
  const endpoint = config.url || ''
  if (endpoint.includes('/auth/login') || endpoint.includes('/auth/register')) return config

  const session = sessionStorage.getItem(SESSION_KEY)
  if (!session) return config

  try {
    const { accessToken, expiresAt } = JSON.parse(session)
    if (accessToken && expiresAt > Date.now()) {
      config.headers.Authorization = `Bearer ${accessToken}`
    }
  } catch {
    sessionStorage.removeItem(SESSION_KEY)
  }

  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status
    const endpoint = error.config?.url || ''

    if (status === 401 && !endpoint.includes('/auth/login') && !endpoint.includes('/auth/register')) {
      window.dispatchEvent(new Event(AUTH_SESSION_EXPIRED_EVENT))
    }
    return Promise.reject(error)
  },
)

export function getApiErrorMessage(error, fallback) {
  return error.response?.data?.message || fallback
}
