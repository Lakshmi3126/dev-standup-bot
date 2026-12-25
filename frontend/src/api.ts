
import axios from 'axios'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  headers: { 'Content-Type': 'application/json' },
  timeout: 15000,
})

api.interceptors.request.use((config) => {
  const token = sessionStorage.getItem('standup-token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (
      error.response?.status === 401 &&
      sessionStorage.getItem('standup-token')
    ) {
      sessionStorage.removeItem('standup-token')
      window.dispatchEvent(new Event('standup-session-expired'))
    }
    return Promise.reject(error)
  }
)

export function apiMessage(error: unknown): string {
  if (axios.isAxiosError(error)) {
    const body = error.response?.data as
      | { message?: string; error?: string }
      | string
      | undefined

    if (typeof body === 'string' && body.trim()) return body
    if (body && typeof body === 'object' && body.message) return body.message

    if (error.response?.status === 401)
      return 'Your session has expired. Sign in again.'

    if (error.response?.status === 403)
      return 'The backend denied this request (403).'

    if (error.code === 'ECONNABORTED')
      return 'The backend took too long to respond. Try again.'

    if (!error.response) {
      return `Could not reach the backend${
        api.defaults.baseURL
          ? ` at ${api.defaults.baseURL}`
          : ' at http://localhost:8082 (Vite API proxy)'
      }. Check that Spring Boot is running.`
    }

    return `Request failed (${error.response.status}). ${
      body && typeof body === 'object' ? body.error ?? '' : ''
    }`.trim()
  }

  return error instanceof Error ? error.message : 'Something went wrong.'
}
