import { useMemo, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { QRCodeSVG } from 'qrcode.react'
import {
  AlertTriangle,
  ArrowLeft,
  Ban,
  Check,
  CheckCircle2,
  Clock,
  Copy,
  ExternalLink,
  Loader2,
  LogIn,
  RefreshCw,
  ReceiptText,
  RotateCcw,
  ShieldCheck,
  XCircle,
} from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { api, ApiError } from '../lib/api'
import { formatCurrency, formatDateTime } from '../lib/format'
import type { Payment } from '../types'
import { StatusBadge } from '../components/StatusBadge'
import { ErrorState, LoadingState } from '../components/States'

type SimulationOutcome = 'PAID' | 'FAILED' | 'CANCELED'

function OrderSummary({ orderId }: { orderId: string }) {
  const orderQuery = useQuery({
    queryKey: ['order', orderId],
    queryFn: () => api.getOrder(orderId),
  })

  if (orderQuery.isPending) {
    return (
      <div className="flex items-center gap-2 py-6 text-sm text-espresso-700" role="status">
        <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
        Carregando itens do pedido...
      </div>
    )
  }

  if (orderQuery.isError) {
    return <p className="py-4 text-sm text-espresso-700">Não foi possível carregar os itens do pedido.</p>
  }

  const order = orderQuery.data
  return (
    <>
      <ul className="mt-4 divide-y divide-espresso-900/10">
        {order.items.map((item) => (
          <li key={item.productId} className="flex items-center justify-between gap-3 py-3 text-sm">
            <div className="min-w-0">
              <p className="truncate font-semibold text-espresso-900">{item.productName}</p>
              <p className="text-xs text-espresso-700">
                {item.quantity} x {formatCurrency(item.unitPrice)}
              </p>
            </div>
            <span className="font-bold">{formatCurrency(item.subtotal)}</span>
          </li>
        ))}
      </ul>
      <div className="mt-3 flex items-center justify-between border-t border-espresso-900/10 pt-4">
        <span className="text-sm font-semibold text-espresso-700">Total</span>
        <span className="font-display text-2xl font-semibold">{formatCurrency(order.totalAmount)}</span>
      </div>
      <dl className="mt-5 space-y-2 border-t border-espresso-900/10 pt-4 text-xs text-espresso-700">
        <div>
          <dt className="font-semibold uppercase tracking-wide">Cliente</dt>
          <dd className="mt-0.5 text-espresso-900">{order.customerName}</dd>
        </div>
        <div>
          <dt className="font-semibold uppercase tracking-wide">E-mail</dt>
          <dd className="mt-0.5 break-all text-espresso-900">{order.customerEmail}</dd>
        </div>
        <div>
          <dt className="font-semibold uppercase tracking-wide">Entrega</dt>
          <dd className="mt-0.5 text-espresso-900">{order.shippingAddress}</dd>
        </div>
      </dl>
    </>
  )
}

export function PaymentPage() {
  const { paymentId = '' } = useParams()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [copied, setCopied] = useState(false)
  const [copyError, setCopyError] = useState<string | null>(null)
  const [activeOutcome, setActiveOutcome] = useState<SimulationOutcome | null>(null)
  const { isAuthenticated } = useAuth()

  const paymentQuery = useQuery({
    queryKey: ['payment', paymentId],
    queryFn: () => api.getPayment(paymentId),
    enabled: paymentId.length > 0,
    refetchInterval: (query) => (query.state.data?.status === 'PENDING' ? 2500 : false),
  })

  const simulateMutation = useMutation({
    mutationFn: ({ id, outcome }: { id: string; outcome: SimulationOutcome }) =>
      api.simulatePayment(id, outcome),
    onMutate: ({ outcome }) => setActiveOutcome(outcome),
    onSuccess: (updated: Payment) => {
      queryClient.setQueryData(['payment', updated.id], updated)
      void queryClient.invalidateQueries({ queryKey: ['payments'] })
      void queryClient.invalidateQueries({ queryKey: ['order', updated.orderId] })
    },
    onSettled: () => setActiveOutcome(null),
  })

  const retryMutation = useMutation({
    mutationFn: (orderId: string) => api.initiatePayment(orderId),
    onSuccess: (newPayment) => {
      queryClient.setQueryData(['payment', newPayment.id], newPayment)
      navigate(`/pagamento/${newPayment.id}`, { replace: true })
    },
  })

  const payment = paymentQuery.data
  const isPending = payment?.status === 'PENDING'

  const statusHeadline = useMemo(() => {
    if (!payment) return ''
    switch (payment.status) {
      case 'PENDING':
        return 'Aguardando pagamento'
      case 'PAID':
        return 'Pagamento confirmado!'
      case 'FAILED':
        return 'Pagamento não aprovado'
      case 'CANCELED':
        return 'Pagamento cancelado'
    }
  }, [payment])

  async function copyPixCode(code: string) {
    setCopyError(null)
    try {
      await navigator.clipboard.writeText(code)
      setCopied(true)
      window.setTimeout(() => setCopied(false), 2500)
    } catch {
      setCopyError('Não foi possível copiar automaticamente. Selecione o código e copie manualmente.')
    }
  }

  if (paymentQuery.isPending) {
    return (
      <div className="container-page py-12">
        <LoadingState label="Carregando dados do pagamento..." />
      </div>
    )
  }

  if (paymentQuery.isError) {
    const isNotFound = paymentQuery.error instanceof ApiError && paymentQuery.error.status === 404
    return (
      <div className="container-page py-12">
        <ErrorState
          title={isNotFound ? 'Pagamento não encontrado' : 'Não foi possível carregar o pagamento'}
          message={paymentQuery.error.message}
          onRetry={isNotFound ? undefined : () => void paymentQuery.refetch()}
        />
        <div className="mt-6 text-center">
          <Link to="/" className="btn-secondary">
            Voltar ao catálogo
          </Link>
        </div>
      </div>
    )
  }

  if (!payment) return null

  const hasQrCode = Boolean(payment.qrCode)
  const showSimulation = payment.sandbox && (isPending || payment.status === 'FAILED' || payment.status === 'CANCELED')
  const canRetry = payment.status === 'FAILED' || payment.status === 'CANCELED'

  return (
    <div className="container-page py-8 sm:py-12">
      <Link
        to="/"
        className="inline-flex items-center gap-2 text-sm font-semibold text-espresso-700 transition hover:text-espresso-900"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Voltar ao catálogo
      </Link>

      <div className="mt-5 flex flex-col gap-2">
        <p className="text-xs font-bold uppercase tracking-[0.18em] text-caramel-600">Pagamento Pix</p>
        <div className="flex flex-wrap items-center gap-3">
          <h1 className="font-display text-3xl font-semibold sm:text-4xl">{statusHeadline}</h1>
          <StatusBadge status={payment.status} />
        </div>
      </div>

      <div className="mt-8 grid gap-6 lg:grid-cols-[1.2fr_0.8fr] lg:items-start">
        <section className="card overflow-hidden" aria-live="polite">
          {isPending && (
            <div className="p-5 sm:p-7">
              <div className="rounded-2xl bg-cream-100 px-4 py-3 text-sm text-espresso-700">
                <p className="flex items-center gap-2 font-semibold text-espresso-900">
                  <Clock className="h-4 w-4 text-caramel-600" aria-hidden="true" />
                  Aguardando a confirmação do pagamento
                </p>
                <p className="mt-1">
                  Pague com Pix usando o QR Code ou o código copia-e-cola ao lado. O status é atualizado
                  automaticamente a cada poucos segundos.
                </p>
              </div>

              <div className="mt-6 grid gap-6 sm:grid-cols-[auto_1fr] sm:items-start">
                <div className="mx-auto rounded-3xl border border-espresso-900/10 bg-white p-4 shadow-sm sm:mx-0">
                  {hasQrCode ? (
                    <QRCodeSVG
                      value={payment.qrCode ?? ''}
                      size={208}
                      bgColor="#FFFFFF"
                      fgColor="#211510"
                      level="M"
                      marginSize={1}
                      title="QR Code Pix para pagamento"
                    />
                  ) : (
                    <div className="flex h-52 w-52 flex-col items-center justify-center gap-2 rounded-2xl bg-cream-100 p-4 text-center text-xs text-espresso-700">
                      <ReceiptText className="h-8 w-8 text-caramel-600" aria-hidden="true" />
                      QR Code indisponível. Use o link de checkout da gateway.
                    </div>
                  )}
                  <p className="mt-2 text-center text-sm font-semibold">
                    {formatCurrency(payment.amount)}
                  </p>
                </div>

                <div className="space-y-4">
                  {payment.checkoutUrl && (
                    <a
                      href={payment.checkoutUrl}
                      target="_blank"
                      rel="noreferrer"
                      className="btn-secondary w-full"
                    >
                      <ExternalLink className="h-4 w-4" aria-hidden="true" />
                      Abrir checkout da gateway
                    </a>
                  )}

                  {hasQrCode && (
                    <div>
                      <label htmlFor="pix-code" className="field-label">
                        Pix copia-e-cola
                      </label>
                      <textarea
                        id="pix-code"
                        readOnly
                        value={payment.qrCode ?? ''}
                        rows={4}
                        className="field-input break-all bg-cream-50 font-mono text-xs"
                        onFocus={(event) => event.currentTarget.select()}
                      />
                      <button
                        type="button"
                        className="btn-primary mt-2 w-full"
                        onClick={() => void copyPixCode(payment.qrCode ?? '')}
                      >
                        {copied ? (
                          <>
                            <Check className="h-4 w-4" aria-hidden="true" />
                            Código copiado!
                          </>
                        ) : (
                          <>
                            <Copy className="h-4 w-4" aria-hidden="true" />
                            Copiar código Pix
                          </>
                        )}
                      </button>
                      <span className="sr-only" aria-live="polite">
                        {copied ? 'Código Pix copiado para a área de transferência' : ''}
                      </span>
                      {copyError && (
                        <p className="field-error" role="alert">
                          {copyError}
                        </p>
                      )}
                    </div>
                  )}

                  <div className="flex flex-wrap items-center justify-between gap-2 rounded-2xl border border-espresso-900/10 bg-white px-4 py-3 text-xs text-espresso-700">
                    <span>
                      Pedido <span className="font-mono font-semibold text-espresso-900">#{payment.orderId.slice(0, 8)}</span>
                    </span>
                    <button
                      type="button"
                      className="inline-flex items-center gap-1.5 font-semibold text-espresso-900 transition hover:text-caramel-600 disabled:opacity-50"
                      onClick={() => void paymentQuery.refetch()}
                      disabled={paymentQuery.isFetching}
                    >
                      <RefreshCw
                        className={`h-3.5 w-3.5 ${paymentQuery.isFetching ? 'animate-spin' : ''}`}
                        aria-hidden="true"
                      />
                      Atualizar status
                    </button>
                  </div>
                </div>
              </div>

              {showSimulation && (
                <div className="mt-6 rounded-2xl border border-dashed border-caramel-500/60 bg-caramel-400/10 p-4 sm:p-5">
                  <p className="flex items-center gap-2 text-sm font-bold text-espresso-900">
                    <ShieldCheck className="h-4 w-4 text-caramel-600" aria-hidden="true" />
                    Ambiente sandbox — simular retorno da gateway
                  </p>
                  {isAuthenticated ? (
                    <>
                      <p className="mt-1 text-xs leading-relaxed text-espresso-700">
                        Nenhuma cobrança real será feita. Escolha um resultado para simular o webhook de pagamento e
                        observar a mudança de estado em tempo real.
                      </p>
                      <div className="mt-4 grid gap-2 sm:grid-cols-3">
                    <button
                      type="button"
                      className="btn-primary bg-emerald-700 px-4 py-2.5 text-xs hover:bg-emerald-800"
                      onClick={() => simulateMutation.mutate({ id: payment.id, outcome: 'PAID' })}
                      disabled={simulateMutation.isPending}
                    >
                      {activeOutcome === 'PAID' ? (
                        <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                      ) : (
                        <CheckCircle2 className="h-4 w-4" aria-hidden="true" />
                      )}
                      Simular aprovado
                    </button>
                    <button
                      type="button"
                      className="btn-secondary px-4 py-2.5 text-xs text-red-800 hover:border-red-300 hover:bg-red-50"
                      onClick={() => simulateMutation.mutate({ id: payment.id, outcome: 'FAILED' })}
                      disabled={simulateMutation.isPending}
                    >
                      {activeOutcome === 'FAILED' ? (
                        <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                      ) : (
                        <XCircle className="h-4 w-4" aria-hidden="true" />
                      )}
                      Simular falha
                    </button>
                    <button
                      type="button"
                      className="btn-secondary px-4 py-2.5 text-xs"
                      onClick={() => simulateMutation.mutate({ id: payment.id, outcome: 'CANCELED' })}
                      disabled={simulateMutation.isPending}
                    >
                      {activeOutcome === 'CANCELED' ? (
                        <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                      ) : (
                        <Ban className="h-4 w-4" aria-hidden="true" />
                      )}
                      Simular cancelamento
                    </button>
                  </div>
                      {simulateMutation.isError && (
                        <p className="field-error" role="alert">
                          {simulateMutation.error.message}
                        </p>
                      )}
                    </>
                  ) : (
                    <>
                      <p className="mt-1 text-xs leading-relaxed text-espresso-700">
                        A simulação do retorno da gateway é uma ação administrativa. Entre com o usuário
                        administrador para aprovar, recusar ou cancelar este pagamento.
                      </p>
                      <Link
                        to="/login"
                        state={{ from: `/pagamento/${payment.id}` }}
                        className="btn-secondary mt-4 px-4 py-2.5 text-xs"
                      >
                        <LogIn className="h-4 w-4" aria-hidden="true" />
                        Entrar como administrador
                      </Link>
                    </>
                  )}
                </div>
              )}
            </div>
          )}

          {payment.status === 'PAID' && (
            <div className="p-6 sm:p-10">
              <div className="flex flex-col items-center text-center">
                <span className="flex h-16 w-16 items-center justify-center rounded-full bg-emerald-100 text-emerald-700">
                  <CheckCircle2 className="h-9 w-9" aria-hidden="true" />
                </span>
                <h2 className="mt-4 font-display text-3xl font-semibold">Tudo certo com o seu pedido!</h2>
                <p className="mt-2 max-w-md text-sm text-espresso-700">
                  Recebemos a confirmação do pagamento de{' '}
                  <strong className="text-espresso-900">{formatCurrency(payment.amount)}</strong>. Seu café já
                  está sendo preparado.
                </p>
              </div>

              <dl className="mx-auto mt-8 grid max-w-md gap-3 rounded-2xl bg-cream-100 p-5 text-sm">
                <div className="flex justify-between gap-4">
                  <dt className="text-espresso-700">Pedido</dt>
                  <dd className="font-mono text-xs font-semibold">#{payment.orderId}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-espresso-700">Transação</dt>
                  <dd className="font-mono text-xs font-semibold">#{payment.id.slice(0, 8)}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-espresso-700">Pago em</dt>
                  <dd className="font-semibold">{formatDateTime(payment.paidAt)}</dd>
                </div>
                <div className="flex justify-between gap-4">
                  <dt className="text-espresso-700">Método</dt>
                  <dd className="font-semibold">{payment.method} · {payment.provider}</dd>
                </div>
              </dl>

              <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
                <Link to="/transacoes" className="btn-primary">
                  <ReceiptText className="h-4 w-4" aria-hidden="true" />
                  Ver histórico de transações
                </Link>
                <Link to="/" className="btn-secondary">
                  Comprar novamente
                </Link>
              </div>
            </div>
          )}

          {(payment.status === 'FAILED' || payment.status === 'CANCELED') && (
            <div className="p-6 sm:p-10">
              <div className="flex flex-col items-center text-center">
                <span
                  className={`flex h-16 w-16 items-center justify-center rounded-full ${
                    payment.status === 'FAILED'
                      ? 'bg-red-100 text-red-700'
                      : 'bg-stone-200 text-stone-700'
                  }`}
                >
                  {payment.status === 'FAILED' ? (
                    <AlertTriangle className="h-8 w-8" aria-hidden="true" />
                  ) : (
                    <Ban className="h-8 w-8" aria-hidden="true" />
                  )}
                </span>
                <h2 className="mt-4 font-display text-3xl font-semibold">
                  {payment.status === 'FAILED' ? 'O pagamento não foi aprovado' : 'O pagamento foi cancelado'}
                </h2>
                <p className="mt-2 max-w-md text-sm text-espresso-700">
                  {payment.status === 'FAILED'
                    ? 'Nenhum valor foi cobrado. Você pode gerar um novo QR Code Pix para este mesmo pedido e tentar novamente.'
                    : 'O tempo ou a solicitação de cancelamento encerrou este pagamento. Gere um novo Pix para concluir o pedido.'}
                </p>
              </div>

              {retryMutation.isError && (
                <p className="mx-auto mt-5 max-w-md rounded-2xl bg-red-50 px-4 py-3 text-sm text-red-800" role="alert">
                  {retryMutation.error.message}
                </p>
              )}

              <div className="mt-8 flex flex-col justify-center gap-3 sm:flex-row">
                {canRetry && (
                  <button
                    type="button"
                    className="btn-primary"
                    onClick={() => retryMutation.mutate(payment.orderId)}
                    disabled={retryMutation.isPending}
                  >
                    {retryMutation.isPending ? (
                      <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                    ) : (
                      <RotateCcw className="h-4 w-4" aria-hidden="true" />
                    )}
                    Gerar novo Pix
                  </button>
                )}
                <Link to="/" className="btn-secondary">
                  Voltar ao catálogo
                </Link>
              </div>
            </div>
          )}
        </section>

        <aside className="card p-5 sm:p-7 lg:sticky lg:top-24" aria-label="Resumo do pedido">
          <h2 className="font-display text-2xl font-semibold">Resumo do pedido</h2>
          <OrderSummary orderId={payment.orderId} />
        </aside>
      </div>
    </div>
  )
}
