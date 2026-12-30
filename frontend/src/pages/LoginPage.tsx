import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, Loader2, LockKeyhole, LogIn } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { loginSchema } from '../lib/schemas'
import type { LoginFormValues } from '../lib/schemas'

interface LoginLocationState {
  from?: string
}

function resolveRedirect(state: unknown): string {
  const from = (state as LoginLocationState | null)?.from
  if (typeof from === 'string' && from.startsWith('/') && !from.startsWith('/login')) {
    return from
  }
  return '/transacoes'
}

export function LoginPage() {
  const { isAuthenticated, login } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  const redirectTo = resolveRedirect(location.state)

  const {
    register,
    handleSubmit,
    formState: { errors },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { username: '', password: '' },
    mode: 'onTouched',
  })

  const loginMutation = useMutation({
    mutationFn: (values: LoginFormValues) => login(values),
    onSuccess: () => {
      navigate(redirectTo, { replace: true })
    },
  })

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />
  }

  const onSubmit = handleSubmit((values) => {
    loginMutation.mutate(values)
  })

  const isSubmitting = loginMutation.isPending

  return (
    <div className="container-page py-8 sm:py-14">
      <Link
        to="/"
        className="inline-flex items-center gap-2 text-sm font-semibold text-espresso-700 transition hover:text-espresso-900"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Voltar ao catálogo
      </Link>

      <div className="mx-auto mt-8 max-w-md">
        <div className="card p-6 sm:p-8">
          <span className="flex h-12 w-12 items-center justify-center rounded-2xl bg-espresso-900 text-caramel-400">
            <LockKeyhole className="h-6 w-6" aria-hidden="true" />
          </span>
          <p className="mt-5 text-xs font-bold uppercase tracking-[0.18em] text-caramel-600">Área administrativa</p>
          <h1 className="mt-1 font-display text-3xl font-semibold">Entrar como administrador</h1>
          <p className="mt-2 text-sm leading-relaxed text-espresso-700">
            O acesso administrativo libera o histórico completo de transações e a simulação de retornos da
            gateway em ambiente sandbox.
          </p>

          {loginMutation.isError && (
            <div
              className="mt-5 rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
              role="alert"
            >
              <p className="font-semibold">Não foi possível entrar.</p>
              <p className="mt-0.5">{loginMutation.error.message}</p>
            </div>
          )}

          <form onSubmit={onSubmit} noValidate className="mt-6 space-y-5" aria-label="Login do administrador">
            <div>
              <label htmlFor="username" className="field-label">
                Usuário
              </label>
              <input
                id="username"
                type="text"
                autoComplete="username"
                placeholder="admin"
                className="field-input"
                aria-invalid={errors.username ? 'true' : 'false'}
                aria-describedby={errors.username ? 'username-error' : undefined}
                disabled={isSubmitting}
                {...register('username')}
              />
              {errors.username && (
                <p id="username-error" className="field-error" role="alert">
                  {errors.username.message}
                </p>
              )}
            </div>

            <div>
              <label htmlFor="password" className="field-label">
                Senha
              </label>
              <input
                id="password"
                type="password"
                autoComplete="current-password"
                placeholder="••••••••"
                className="field-input"
                aria-invalid={errors.password ? 'true' : 'false'}
                aria-describedby={errors.password ? 'password-error' : undefined}
                disabled={isSubmitting}
                {...register('password')}
              />
              {errors.password && (
                <p id="password-error" className="field-error" role="alert">
                  {errors.password.message}
                </p>
              )}
            </div>

            <button type="submit" className="btn-primary w-full" disabled={isSubmitting}>
              {isSubmitting ? (
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
              ) : (
                <LogIn className="h-4 w-4" aria-hidden="true" />
              )}
              {isSubmitting ? 'Entrando...' : 'Entrar'}
            </button>
          </form>

          <p className="mt-5 text-xs leading-relaxed text-espresso-700">
            As credenciais são configuradas por variáveis de ambiente no backend
            (<code className="rounded bg-cream-100 px-1 py-0.5">AUTH_ADMIN_USERNAME</code> e{' '}
            <code className="rounded bg-cream-100 px-1 py-0.5">AUTH_ADMIN_PASSWORD</code>) e nunca ficam expostas
            no front-end.
          </p>
        </div>
      </div>
    </div>
  )
}
