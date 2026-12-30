import type { PaymentStatus } from '../types'
import { statusLabel } from '../lib/format'

const STYLES: Record<PaymentStatus, string> = {
  PENDING: 'bg-amber-100 text-amber-900 ring-amber-300',
  PAID: 'bg-emerald-100 text-emerald-900 ring-emerald-300',
  FAILED: 'bg-red-100 text-red-900 ring-red-300',
  CANCELED: 'bg-stone-200 text-stone-800 ring-stone-300',
}

const DOTS: Record<PaymentStatus, string> = {
  PENDING: 'bg-amber-500 animate-pulse',
  PAID: 'bg-emerald-600',
  FAILED: 'bg-red-600',
  CANCELED: 'bg-stone-500',
}

export function StatusBadge({ status }: { status: PaymentStatus }) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-3 py-1 text-xs font-semibold ring-1 ring-inset ${STYLES[status]}`}
    >
      <span className={`h-1.5 w-1.5 rounded-full ${DOTS[status]}`} aria-hidden="true" />
      {statusLabel(status)}
    </span>
  )
}
