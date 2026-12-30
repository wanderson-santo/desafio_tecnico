import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { AuthProvider } from '../context/AuthContext'
import { ProtectedRoute } from '../components/ProtectedRoute'
import { ApiError, api } from '../lib/api'
import { AUTH_TOKEN_STORAGE_KEY, clearAuthToken } from '../lib/authToken'
import { LoginPage } from './LoginPage'

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../lib/api')>()
  return {
    ...actual,
    api: {
      ...actual.api,
      login: vi.fn(),
      me: vi.fn(),
    },
  }
})

function renderApp(initialEntry: string | { pathname: string; state?: unknown }) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route
              path="/transacoes"
              element={
                <ProtectedRoute>
                  <div>Histórico protegido</div>
                </ProtectedRoute>
              }
            />
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('autenticação administrativa', () => {
  beforeEach(() => {
    clearAuthToken()
    vi.clearAllMocks()
  })

  it('redireciona visitantes não autenticados de /transacoes para o login', async () => {
    renderApp('/transacoes')

    expect(await screen.findByRole('heading', { name: /entrar como administrador/i })).toBeInTheDocument()
    expect(screen.queryByText('Histórico protegido')).not.toBeInTheDocument()
  })

  it('valida campos obrigatórios antes de chamar a API', async () => {
    const user = userEvent.setup()
    renderApp('/login')

    await user.click(screen.getByRole('button', { name: /^entrar$/i }))

    expect(await screen.findByText('Informe o usuário')).toBeInTheDocument()
    expect(screen.getByText('Informe a senha')).toBeInTheDocument()
    expect(api.login).not.toHaveBeenCalled()
  })

  it('mostra erro quando as credenciais são inválidas', async () => {
    const user = userEvent.setup()
    vi.mocked(api.login).mockRejectedValue(new ApiError('Usuário ou senha inválidos.', 401, 'UNAUTHORIZED'))
    renderApp('/login')

    await user.type(screen.getByLabelText(/usuário/i), 'admin')
    await user.type(screen.getByLabelText(/senha/i), 'errada')
    await user.click(screen.getByRole('button', { name: /^entrar$/i }))

    expect(await screen.findByText('Usuário ou senha inválidos.')).toBeInTheDocument()
    expect(screen.getByRole('alert')).toBeInTheDocument()
  })

  it('faz login, guarda o token na sessão e volta para a rota solicitada', async () => {
    const user = userEvent.setup()
    vi.mocked(api.login).mockResolvedValue({
      accessToken: 'jwt-admin',
      tokenType: 'Bearer',
      expiresIn: 3600,
      username: 'admin',
    })
    vi.mocked(api.me).mockResolvedValue({ username: 'admin', roles: ['ADMIN'] })
    renderApp({ pathname: '/login', state: { from: '/transacoes' } })

    await user.type(screen.getByLabelText(/usuário/i), 'admin')
    await user.type(screen.getByLabelText(/senha/i), 'cafeaurora-admin')
    await user.click(screen.getByRole('button', { name: /^entrar$/i }))

    expect(await screen.findByText('Histórico protegido')).toBeInTheDocument()
    expect(api.login).toHaveBeenCalledWith({ username: 'admin', password: 'cafeaurora-admin' })
    expect(window.sessionStorage.getItem(AUTH_TOKEN_STORAGE_KEY)).toBe('jwt-admin')
  })
})
