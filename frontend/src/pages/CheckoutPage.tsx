import { useEffect } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { ArrowLeft, Loader2, Lock, ShoppingBag, ShieldCheck } from 'lucide-react'
import { api, ApiError } from '../lib/api'
import { buildOrderPayload } from '../lib/checkout'
import { checkoutSchema } from '../lib/schemas'
import type { CheckoutFormValues } from '../lib/schemas'
import { formatCurrency } from '../lib/format'
import { useCart } from '../context/CartContext'
import { EmptyState } from '../components/States'

type CheckoutField = 'customerName' | 'customerEmail' | 'shippingAddress'

export function CheckoutPage() {
  const { items, totalItems, totalPrice, clearCart } = useCart()
  const navigate = useNavigate()

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors },
  } = useForm<CheckoutFormValues>({
    resolver: zodResolver(checkoutSchema),
    defaultValues: { customerName: '', customerEmail: '', shippingAddress: '' },
    mode: 'onTouched',
  })

  const createPaymentMutation = useMutation({
    mutationFn: async (values: CheckoutFormValues) => {
      const order = await api.createOrder(buildOrderPayload(values, items))
      return api.initiatePayment(order.id)
    },
    onSuccess: (payment) => {
      clearCart()
      navigate(`/pagamento/${payment.id}`, { replace: true })
    },
    onError: (error) => {
      if (error instanceof ApiError && error.fieldErrors) {
        const fields: CheckoutField[] = ['customerName', 'customerEmail', 'shippingAddress']
        for (const field of fields) {
          const message = error.fieldErrors[field]
          if (message) {
            setError(field, { type: 'server', message })
          }
        }
      }
    },
  })

  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }, [])

  if (items.length === 0) {
    return (
      <div className="container-page py-16">
        <EmptyState
          icon={<ShoppingBag className="h-6 w-6" aria-hidden="true" />}
          title="Seu carrinho está vazio"
          description="Adicione seus cafés favoritos ao carrinho para seguir para o checkout."
          action={
            <Link to="/" className="btn-primary">
              Explorar catálogo
            </Link>
          }
        />
      </div>
    )
  }

  const onSubmit = handleSubmit((values) => {
    createPaymentMutation.mutate(values)
  })

  const isSubmitting = createPaymentMutation.isPending
  const generalError = createPaymentMutation.isError ? createPaymentMutation.error.message : null

  return (
    <div className="container-page py-8 sm:py-12">
      <Link
        to="/"
        className="inline-flex items-center gap-2 text-sm font-semibold text-espresso-700 transition hover:text-espresso-900"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Continuar comprando
      </Link>

      <div className="mt-5 flex flex-col gap-2">
        <p className="text-xs font-bold uppercase tracking-[0.18em] text-caramel-600">Finalizar pedido</p>
        <h1 className="font-display text-3xl font-semibold sm:text-4xl">Checkout</h1>
        <p className="max-w-2xl text-sm leading-relaxed text-espresso-700">
          Preencha seus dados de entrega. Ao confirmar, o pedido é criado no servidor e um QR Code Pix é gerado
          para pagamento imediato.
        </p>
      </div>

      <div className="mt-8 grid gap-6 lg:grid-cols-[1.15fr_0.85fr] lg:items-start">
        <form onSubmit={onSubmit} noValidate className="card p-5 sm:p-7" aria-label="Dados de entrega">
          <div className="flex items-center gap-3">
            <span className="flex h-9 w-9 items-center justify-center rounded-full bg-espresso-900 text-sm font-bold text-cream-50">
              1
            </span>
            <div>
              <h2 className="font-display text-2xl font-semibold">Dados de entrega</h2>
              <p className="text-xs text-espresso-700">Usados apenas para identificar e enviar o seu pedido.</p>
            </div>
          </div>

          {createPaymentMutation.isError && (
            <div
              className="mt-5 rounded-2xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
              role="alert"
            >
              <p className="font-semibold">Não foi possível iniciar o pagamento.</p>
              <p className="mt-0.5">{generalError}</p>
            </div>
          )}

          <div className="mt-6 space-y-5">
            <div>
              <label htmlFor="customerName" className="field-label">
                Nome completo
              </label>
              <input
                id="customerName"
                type="text"
                autoComplete="name"
                placeholder="Ex.: Maria Silva"
                className="field-input"
                aria-invalid={errors.customerName ? 'true' : 'false'}
                aria-describedby={errors.customerName ? 'customerName-error' : undefined}
                disabled={isSubmitting}
                {...register('customerName')}
              />
              {errors.customerName && (
                <p id="customerName-error" className="field-error" role="alert">
                  {errors.customerName.message}
                </p>
              )}
            </div>

            <div>
              <label htmlFor="customerEmail" className="field-label">
                E-mail
              </label>
              <input
                id="customerEmail"
                type="email"
                autoComplete="email"
                placeholder="voce@email.com"
                className="field-input"
                aria-invalid={errors.customerEmail ? 'true' : 'false'}
                aria-describedby={errors.customerEmail ? 'customerEmail-error' : undefined}
                disabled={isSubmitting}
                {...register('customerEmail')}
              />
              {errors.customerEmail && (
                <p id="customerEmail-error" className="field-error" role="alert">
                  {errors.customerEmail.message}
                </p>
              )}
            </div>

            <div>
              <label htmlFor="shippingAddress" className="field-label">
                Endereço de entrega
              </label>
              <textarea
                id="shippingAddress"
                rows={3}
                autoComplete="street-address"
                placeholder="Rua, número, complemento, bairro, cidade/UF e CEP"
                className="field-input resize-y"
                aria-invalid={errors.shippingAddress ? 'true' : 'false'}
                aria-describedby={errors.shippingAddress ? 'shippingAddress-error' : undefined}
                disabled={isSubmitting}
                {...register('shippingAddress')}
              />
              {errors.shippingAddress && (
                <p id="shippingAddress-error" className="field-error" role="alert">
                  {errors.shippingAddress.message}
                </p>
              )}
            </div>
          </div>

          <button type="submit" className="btn-primary mt-7 w-full py-3.5" disabled={isSubmitting}>
            {isSubmitting ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />
                Criando pedido e gerando Pix...
              </>
            ) : (
              <>
                <Lock className="h-4 w-4" aria-hidden="true" />
                Criar pedido e gerar Pix
              </>
            )}
          </button>

          <p className="mt-4 flex items-start gap-2 text-xs leading-relaxed text-espresso-700">
            <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-moss-600" aria-hidden="true" />
            O processamento acontece com segurança no nosso backend. Nenhuma credencial da gateway de pagamento
            é enviada ao navegador.
          </p>
        </form>

        <aside className="card p-5 sm:p-7 lg:sticky lg:top-24" aria-label="Resumo do pedido">
          <div className="flex items-center justify-between">
            <h2 className="font-display text-2xl font-semibold">Resumo do pedido</h2>
            <span className="rounded-full bg-cream-100 px-3 py-1 text-xs font-bold text-espresso-700">
              {totalItems} {totalItems === 1 ? 'item' : 'itens'}
            </span>
          </div>

          <ul className="mt-5 divide-y divide-espresso-900/10">
            {items.map(({ product, quantity }) => (
              <li key={product.id} className="flex items-center gap-3 py-3">
                <div className="relative h-14 w-14 shrink-0 overflow-hidden rounded-xl bg-cream-200">
                  <img src={product.imageUrl} alt="" className="h-full w-full object-cover" />
                  <span className="absolute -right-0 -top-0 flex h-5 min-w-5 items-center justify-center rounded-bl-lg bg-espresso-900 px-1 text-[10px] font-bold text-cream-50">
                    {quantity}x
                  </span>
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-sm font-semibold">{product.name}</p>
                  <p className="truncate text-xs text-espresso-700">{product.origin}</p>
                </div>
                <span className="text-sm font-bold">{formatCurrency(product.price * quantity)}</span>
              </li>
            ))}
          </ul>

          <div className="mt-5 space-y-2 border-t border-espresso-900/10 pt-4 text-sm">
            <div className="flex justify-between text-espresso-700">
              <span>Subtotal</span>
              <span>{formatCurrency(totalPrice)}</span>
            </div>
            <div className="flex justify-between text-espresso-700">
              <span>Entrega</span>
              <span className="font-medium text-moss-600">Grátis</span>
            </div>
            <div className="flex justify-between pt-2 font-display text-2xl font-semibold text-espresso-900">
              <span>Total</span>
              <span>{formatCurrency(totalPrice)}</span>
            </div>
          </div>

          <div className="mt-5 rounded-2xl bg-cream-100 px-4 py-3 text-xs leading-relaxed text-espresso-700">
            <p className="font-semibold text-espresso-900">Como funciona o pagamento</p>
            <p className="mt-1">
              Após criar o pedido, você será levado para a tela de pagamento com o QR Code Pix e o código
              copia-e-cola. O status é atualizado automaticamente.
            </p>
          </div>
        </aside>
      </div>
    </div>
  )
}
