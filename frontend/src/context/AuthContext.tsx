import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import { api } from '../lib/api'
import { clearAuthToken, getAuthToken, setAuthToken } from '../lib/authToken'
import type { AuthUser, LoginPayload } from '../types'

interface AuthContextValue {
  user: AuthUser | null
  isLoading: boolean
  isAuthenticated: boolean
  login: (payload: LoginPayload) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<AuthContextValue | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AuthUser | null>(null)
  const [isLoading, setIsLoading] = useState(() => getAuthToken() !== null)

  useEffect(() => {
    let active = true
    const token = getAuthToken()
    if (!token) {
      return
    }

    api
      .me()
      .then((authenticated) => {
        if (active) setUser(authenticated)
      })
      .catch(() => {
        clearAuthToken()
        if (active) setUser(null)
      })
      .finally(() => {
        if (active) setIsLoading(false)
      })

    return () => {
      active = false
    }
  }, [])

  const login = useCallback(async (payload: LoginPayload) => {
    const response = await api.login(payload)
    setAuthToken(response.accessToken)
    try {
      const authenticated = await api.me()
      setUser(authenticated)
    } catch (error) {
      clearAuthToken()
      setUser(null)
      throw error
    }
  }, [])

  const logout = useCallback(() => {
    clearAuthToken()
    setUser(null)
  }, [])

  const value = useMemo<AuthContextValue>(
    () => ({
      user,
      isLoading,
      isAuthenticated: user !== null,
      login,
      logout,
    }),
    [user, isLoading, login, logout],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext)
  if (!context) {
    throw new Error('useAuth deve ser usado dentro de AuthProvider')
  }
  return context
}
