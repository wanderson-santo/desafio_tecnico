import { useEffect } from 'react'
import { Link } from 'react-router-dom'
import { Minus, Plus, ShoppingBag, Trash2, X } from 'lucide-react'
import { useCart } from '../context/CartContext'
import { formatCurrency } from '../lib/format'

export function CartDrawer() {
  const { items, totalItems, totalPrice, isCartOpen, closeCart, increment, decrement, removeItem } =
    useCart()

  useEffect(() => {
    if (!isCartOpen) return
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') closeCart()
    }
    document.addEventListener('keydown', onKeyDown)
    const previousOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', onKeyDown)
      document.body.style.overflow = previousOverflow
    }
  }, [isCartOpen, closeCart])

  if (!isCartOpen) return null

  return (
    <div className="fixed inset-0 z-50 flex justify-end" role="dialog" aria-modal="true" aria-label="Carrinho de compras">
      <button
        type="button"
        className="absolute inset-0 bg-espresso-900/50 backdrop-blur-sm"
        aria-label="Fechar carrinho"
        onClick={closeCart}
      />
      <aside className="relative flex h-full w-full max-w-md flex-col bg-cream-50 shadow-2xl animate-fade-up">
        <header className="flex items-center justify-between border-b border-espresso-900/10 px-5 py-4">
          <div className="flex items-center gap-2">
            <ShoppingBag className="h-5 w-5 text-caramel-600" aria-hidden="true" />
            <h2 className="font-display text-xl font-semibold">
              Seu carrinho {totalItems > 0 && <span className="text-espresso-700">({totalItems})</span>}
            </h2>
          </div>
          <button
            type="button"
            className="rounded-full p-2 text-espresso-700 transition hover:bg-cream-100 hover:text-espresso-900"
            onClick={closeCart}
            aria-label="Fechar carrinho"
            autoFocus
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </header>

        {items.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-3 px-6 text-center">
            <span className="flex h-14 w-14 items-center justify-center rounded-full bg-cream-100 text-espresso-700">
              <ShoppingBag className="h-7 w-7" aria-hidden="true" />
            </span>
            <p className="font-display text-xl font-semibold">Seu carrinho está vazio</p>
            <p className="text-sm text-espresso-700">
              Explore nosso catálogo e escolha o café perfeito para o seu momento.
            </p>
            <Link to="/" className="btn-primary mt-2" onClick={closeCart}>
              Ver catálogo
            </Link>
          </div>
        ) : (
          <>
            <ul className="flex-1 space-y-4 overflow-y-auto px-5 py-4">
              {items.map(({ product, quantity }) => (
                <li key={product.id} className="card flex gap-3 p-3">
                  <div className="h-20 w-20 shrink-0 overflow-hidden rounded-2xl bg-cream-200">
                    <img
                      src={product.imageUrl}
                      alt={`Café ${product.name}`}
                      className="h-full w-full object-cover"
                    />
                  </div>
                  <div className="flex min-w-0 flex-1 flex-col">
                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <p className="truncate font-semibold text-espresso-900">{product.name}</p>
                        <p className="truncate text-xs text-espresso-700">{product.origin}</p>
                      </div>
                      <button
                        type="button"
                        className="rounded-full p-1.5 text-espresso-700 transition hover:bg-red-50 hover:text-red-700"
                        onClick={() => removeItem(product.id)}
                        aria-label={`Remover ${product.name} do carrinho`}
                      >
                        <Trash2 className="h-4 w-4" aria-hidden="true" />
                      </button>
                    </div>
                    <div className="mt-auto flex items-center justify-between pt-2">
                      <div className="flex items-center gap-1 rounded-full border border-espresso-900/15 bg-white p-1">
                        <button
                          type="button"
                          className="rounded-full p-1 transition hover:bg-cream-100"
                          onClick={() => decrement(product.id)}
                          aria-label={`Diminuir quantidade de ${product.name}`}
                        >
                          <Minus className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                        <span className="w-6 text-center text-sm font-bold" aria-live="polite">
                          {quantity}
                        </span>
                        <button
                          type="button"
                          className="rounded-full p-1 transition hover:bg-cream-100 disabled:opacity-40"
                          onClick={() => increment(product.id)}
                          disabled={quantity >= Math.min(product.stock, 99)}
                          aria-label={`Aumentar quantidade de ${product.name}`}
                        >
                          <Plus className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                      </div>
                      <span className="text-sm font-bold text-espresso-900">
                        {formatCurrency(product.price * quantity)}
                      </span>
                    </div>
                  </div>
                </li>
              ))}
            </ul>

            <footer className="space-y-3 border-t border-espresso-900/10 bg-white/70 px-5 py-4">
              <div className="flex items-center justify-between text-sm text-espresso-700">
                <span>Subtotal</span>
                <span className="font-semibold text-espresso-900">{formatCurrency(totalPrice)}</span>
              </div>
              <p className="text-xs text-espresso-700">Frete calculado na finalização do pedido.</p>
              <Link to="/checkout" className="btn-primary w-full" onClick={closeCart}>
                Ir para o checkout
              </Link>
              <button type="button" className="btn-secondary w-full" onClick={closeCart}>
                Continuar comprando
              </button>
            </footer>
          </>
        )}
      </aside>
    </div>
  )
}
