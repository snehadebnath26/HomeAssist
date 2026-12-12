import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, AUTH_SESSION_EXPIRED_EVENT } from '../lib/api.js'
import { AuthContext, isSupportedRole, SESSION_KEY } from './auth.js'

function readSession() {
  try {
    const session = JSON.parse(sessionStorage.getItem(SESSION_KEY))
    if (
      !session?.accessToken
      || !session?.account
      || !isSupportedRole(session.account.role)
      || !Number.isFinite(session.expiresAt)
      || session.expiresAt <= Date.now()
    ) {
      sessionStorage.removeItem(SESSION_KEY)
      return null
    }
    return session
  } catch {
    sessionStorage.removeItem(SESSION_KEY)
    return null
  }
}

export function AuthProvider({ children }) {
  const navigate = useNavigate()
  const [session, setSession] = useState(readSession)

  const logout = useCallback(() => {
    sessionStorage.removeItem(SESSION_KEY)
    setSession(null)
    navigate('/login', { replace: true })
  }, [navigate])

  useEffect(() => {
    const handleExpiredSession = () => {
      sessionStorage.removeItem(SESSION_KEY)
      setSession(null)
      navigate('/login', {
        replace: true,
        state: { message: 'Your session expired. Please sign in again.' },
      })
    }
    window.addEventListener(AUTH_SESSION_EXPIRED_EVENT, handleExpiredSession)
    return () => {
      window.removeEventListener(AUTH_SESSION_EXPIRED_EVENT, handleExpiredSession)
    }
  }, [navigate])

  useEffect(() => {
    if (!session) return undefined

    const timeout = window.setTimeout(
      logout,
      Math.max(0, session.expiresAt - Date.now()),
    )
    return () => window.clearTimeout(timeout)
  }, [logout, session])

  const login = useCallback(async (email, password) => {
    const { data } = await api.post('/auth/login', { email, password })
    const account = data.account
    if (
      data.tokenType !== 'Bearer'
      || typeof data.accessToken !== 'string'
      || !data.accessToken
      || !isSupportedRole(account?.role)
      || (account.role !== 'ADMIN' && (!Number.isInteger(account.principalId) || account.principalId <= 0))
      || !Number.isFinite(data.expiresIn)
      || data.expiresIn <= 0
    ) {
      throw new Error('The sign-in response was incomplete. Please try again.')
    }

    const nextSession = {
      accessToken: data.accessToken,
      account: {
        email: account.email,
        role: account.role,
        principalId: account.principalId,
      },
      expiresAt: Date.now() + data.expiresIn * 1000,
    }
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(nextSession))
    setSession(nextSession)
    return nextSession.account
  }, [])

  const value = useMemo(() => ({
    account: session?.account ?? null,
    isAuthenticated: Boolean(session),
    login,
    logout,
  }), [login, logout, session])

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}
