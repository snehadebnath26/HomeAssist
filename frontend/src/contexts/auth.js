import { createContext, useContext } from 'react'

export const SESSION_KEY = 'homeassist.auth-session'
export const AuthContext = createContext(null)

const rolePaths = {
  RESIDENT: '/resident',
  TECHNICIAN: '/technician',
  ADMIN: '/admin',
}

export function getDashboardPath(role) {
  return rolePaths[role] || '/'
}

export function isSupportedRole(role) {
  return Object.hasOwn(rolePaths, role)
}

export function useAuth() {
  const context = useContext(AuthContext)
  if (!context) throw new Error('useAuth must be used within AuthProvider.')
  return context
}
