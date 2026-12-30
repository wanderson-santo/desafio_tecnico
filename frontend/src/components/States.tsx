import { AlertTriangle, RefreshCw } from 'lucide-react'
import type { ReactNode } from 'react'

export function LoadingState({ label = 'Carregando...' }: { label?: string }) {
  return (
    <div className="flex flex-col items-center justify-center gap-3 py-16 text-espresso-700" role="status">
      <span className="h-8 w-8 animate-spin rounded-full border-2 border-espresso-900/20 border-t-caramel-500" />
      <span className="text-sm font-medium">{label}</span>
    </div>
  )
}

export function ErrorState({
  title = 'Algo saiu do esperado',
  message,
  onRetry,
}: {
  title?: string
  message: string
  onRetry?: () => void
}) {
  return (
    <div
      className="card flex flex-col items-center gap-3 px-6 py-12 text-center"
      role="alert"
    >
      <span className="flex h-12 w-12 items-center justify-center rounded-full bg-red-100 text-red-700">
        <AlertTriangle className="h-6 w-6" aria-hidden="true" />
      </span>
      <h2 className="font-display text-2xl font-semibold text-espresso-900">{title}</h2>
      <p className="max-w-md text-sm text-espresso-700">{message}</p>
      {onRetry && (
        <button type="button" className="btn-secondary mt-2" onClick={onRetry}>
          <RefreshCw className="h-4 w-4" aria-hidden="true" />
          Tentar novamente
        </button>
      )}
    </div>
  )
}

export function EmptyState({
  icon,
  title,
  description,
  action,
}: {
  icon?: ReactNode
  title: string
  description: string
  action?: ReactNode
}) {
  return (
    <div className="card flex flex-col items-center gap-3 px-6 py-14 text-center">
      {icon && (
        <span className="flex h-12 w-12 items-center justify-center rounded-full bg-cream-100 text-espresso-700">
          {icon}
        </span>
      )}
      <h2 className="font-display text-2xl font-semibold text-espresso-900">{title}</h2>
      <p className="max-w-md text-sm text-espresso-700">{description}</p>
      {action && <div className="mt-2">{action}</div>}
    </div>
  )
}
