import { Link, useSearchParams } from 'react-router-dom'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import {
  ArrowLeft,
  ArrowRight,
  ChevronRight,
  ReceiptText,
  RefreshCw,
} from 'lucide-react'
import { api } from '../lib/api'
import { formatCurrency, formatDateTime, statusLabel } from '../lib/format'
import type { PaymentStatus } from '../types'
import { StatusBadge } from '../components/StatusBadge'
import { EmptyState, ErrorState, LoadingState } from '../components/States'

const STATUS_FILTERS: Array<{ value: PaymentStatus | null; label: string }> = [
  { value: null, label: 'Todos' },
  { value: 'PENDING', label: 'Aguardando' },
  { value: 'PAID', label: 'Pago' },
  { value: 'FAILED', label: 'Falhou' },
  { value: 'CANCELED', label: 'Cancelado' },
]

const PAGE_SIZE = 8

function parseStatus(value: string | null): PaymentStatus | null {
  if (value === 'PENDING' || value === 'PAID' || value === 'FAILED' || value === 'CANCELED') {
    return value
  }
  return null
}

function parsePage(value: string | null): number {
  const parsed = Number.parseInt(value ?? '0', 10)
  return Number.isFinite(parsed) && parsed >= 0 ? parsed : 0
}

export function TransactionsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const status = parseStatus(searchParams.get('status'))
  const page = parsePage(searchParams.get('page'))

  const paymentsQuery = useQuery({
    queryKey: ['payments', status, page],
    queryFn: () =>
      api.listPayments({ status: status ?? undefined, page, size: PAGE_SIZE }),
    placeholderData: keepPreviousData,
    refetchInterval: (query) =>
      query.state.data?.content.some((item) => item.status === 'PENDING') ? 5000 : false,
  })

  function updateFilters(nextStatus: PaymentStatus | null, nextPage = 0) {
    const params = new URLSearchParams()
    if (nextStatus) params.set('status', nextStatus)
    if (nextPage > 0) params.set('page', String(nextPage))
    setSearchParams(params)
  }

  const data = paymentsQuery.data
  const payments = data?.content ?? []
  const isInitialLoading = paymentsQuery.isPending
  const isRefreshing = paymentsQuery.isFetching && !isInitialLoading

  return (
    <div className="container-page py-8 sm:py-12">
      <Link
        to="/"
        className="inline-flex items-center gap-2 text-sm font-semibold text-espresso-700 transition hover:text-espresso-900"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Voltar ao catálogo
      </Link>

      <div className="mt-5 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.18em] text-caramel-600">Histórico</p>
          <h1 className="mt-1 font-display text-3xl font-semibold sm:text-4xl">Transações</h1>
          <p className="mt-2 max-w-2xl text-sm leading-relaxed text-espresso-700">
            Acompanhe todos os pagamentos iniciados na loja. Filtre por status e abra uma transação para ver o
            QR Code ou os detalhes do pedido.
          </p>
        </div>
        <button
          type="button"
          className="btn-secondary self-start sm:self-auto"
          onClick={() => void paymentsQuery.refetch()}
          disabled={paymentsQuery.isFetching}
        >
          <RefreshCw
            className={`h-4 w-4 ${isRefreshing ? 'animate-spin' : ''}`}
            aria-hidden="true"
          />
          Atualizar
        </button>
      </div>

      <div className="card mt-8 flex flex-wrap items-center gap-2 p-4 sm:p-5" role="group" aria-label="Filtrar transações por status">
        <span className="mr-1 text-sm font-semibold text-espresso-700">Status:</span>
        {STATUS_FILTERS.map((filter) => {
          const active = status === filter.value
          return (
            <button
              key={filter.label}
              type="button"
              aria-pressed={active}
              onClick={() => updateFilters(filter.value)}
              className={`rounded-full px-4 py-2 text-sm font-semibold transition ${
                active
                  ? 'bg-espresso-900 text-cream-50'
                  : 'border border-espresso-900/15 bg-white text-espresso-700 hover:border-espresso-900/30'
              }`}
            >
              {filter.label}
            </button>
          )
        })}
      </div>

      <div className="mt-5 flex items-center justify-between gap-3">
        <p className="text-sm text-espresso-700" aria-live="polite">
          {data
            ? `${data.totalElements} ${data.totalElements === 1 ? 'transação encontrada' : 'transações encontradas'}${
                status ? ` · filtro: ${statusLabel(status)}` : ''
              }`
            : 'Carregando transações...'}
        </p>
        {isRefreshing && (
          <span className="flex items-center gap-1.5 text-xs font-medium text-espresso-700">
            <RefreshCw className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
            Atualizando...
          </span>
        )}
      </div>

      <div className="mt-4">
        {isInitialLoading && <LoadingState label="Carregando transações..." />}

        {paymentsQuery.isError && !isInitialLoading && (
          <ErrorState
            title="Não foi possível carregar as transações"
            message={paymentsQuery.error.message}
            onRetry={() => void paymentsQuery.refetch()}
          />
        )}

        {data && payments.length === 0 && (
          <EmptyState
            icon={<ReceiptText className="h-6 w-6" aria-hidden="true" />}
            title="Nenhuma transação encontrada"
            description={
              status
                ? `Não há transações com o status "${statusLabel(status)}". Tente outro filtro ou acompanhe novas compras.`
                : 'Ainda não há pagamentos registrados. Escolha seus cafés favoritos e finalize um pedido para começar.'
            }
            action={
              <div className="flex flex-wrap justify-center gap-2">
                {status && (
                  <button type="button" className="btn-secondary" onClick={() => updateFilters(null)}>
                    Limpar filtro
                  </button>
                )}
                <Link to="/" className="btn-primary">
                  Ir para o catálogo
                </Link>
              </div>
            }
          />
        )}

        {data && payments.length > 0 && (
          <ul className="space-y-3">
            {payments.map((payment) => (
              <li key={payment.id}>
                <Link
                  to={`/pagamento/${payment.id}`}
                  className="card group block p-4 transition hover:-translate-y-0.5 hover:border-caramel-500/50 hover:shadow-xl sm:p-5"
                >
                  <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                    <div className="flex min-w-0 items-start gap-4">
                      <span className="mt-0.5 flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-cream-100 text-espresso-700">
                        <ReceiptText className="h-5 w-5" aria-hidden="true" />
                      </span>
                      <div className="min-w-0">
                        <div className="flex flex-wrap items-center gap-2">
                          <p className="font-semibold text-espresso-900">{payment.customerName}</p>
                          <StatusBadge status={payment.status} />
                        </div>
                        <p className="truncate text-sm text-espresso-700">{payment.customerEmail}</p>
                        <p className="mt-1.5 flex flex-wrap gap-x-4 gap-y-1 text-xs text-espresso-700">
                          <span>
                            Pedido <span className="font-mono font-semibold text-espresso-900">#{payment.orderId.slice(0, 8)}</span>
                          </span>
                          <span>
                            Transação <span className="font-mono font-semibold text-espresso-900">#{payment.id.slice(0, 8)}</span>
                          </span>
                          <span>Criada em {formatDateTime(payment.createdAt)}</span>
                          {payment.paidAt && <span>Paga em {formatDateTime(payment.paidAt)}</span>}
                        </p>
                      </div>
                    </div>

                    <div className="flex shrink-0 items-center justify-between gap-4 border-t border-espresso-900/10 pt-3 sm:border-0 sm:pt-0">
                      <div className="text-left sm:text-right">
                        <p className="font-display text-2xl font-semibold text-espresso-900">
                          {formatCurrency(payment.amount)}
                        </p>
                        <p className="text-xs text-espresso-700">
                          {payment.method} · {payment.provider}
                        </p>
                      </div>
                      <ChevronRight
                        className="h-5 w-5 text-espresso-700 transition group-hover:translate-x-0.5 group-hover:text-caramel-600"
                        aria-hidden="true"
                      />
                    </div>
                  </div>
                </Link>
              </li>
            ))}
          </ul>
        )}
      </div>

      {data && data.totalPages > 1 && (
        <nav className="mt-8 flex items-center justify-between gap-3" aria-label="Paginação de transações">
          <button
            type="button"
            className="btn-secondary"
            disabled={data.first || paymentsQuery.isFetching}
            onClick={() => updateFilters(status, page - 1)}
          >
            <ArrowLeft className="h-4 w-4" aria-hidden="true" />
            Anterior
          </button>
          <span className="text-sm font-semibold text-espresso-700">
            Página {data.page + 1} de {data.totalPages}
          </span>
          <button
            type="button"
            className="btn-secondary"
            disabled={data.last || paymentsQuery.isFetching}
            onClick={() => updateFilters(status, page + 1)}
          >
            Próxima
            <ArrowRight className="h-4 w-4" aria-hidden="true" />
          </button>
        </nav>
      )}
    </div>
  )
}
