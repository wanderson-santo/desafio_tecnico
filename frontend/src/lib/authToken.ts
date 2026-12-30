export const AUTH_TOKEN_STORAGE_KEY = 'cafe-aurora-admin-token-v1'

export function getAuthToken(): string | null {
  try {
    return window.sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)
  } catch {
    return null
  }
}

export function setAuthToken(token: string): void {
  try {
    window.sessionStorage.setItem(AUTH_TOKEN_STORAGE_KEY, token)
  } catch {
    // sessionStorage indisponível (modo privado etc.) — token fica apenas em memória na sessão atual
  }
}

export function clearAuthToken(): void {
  try {
    window.sessionStorage.removeItem(AUTH_TOKEN_STORAGE_KEY)
  } catch {
    // ignora falha de storage
  }
}
