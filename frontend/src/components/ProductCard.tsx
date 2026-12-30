import { useState } from 'react'
import { Coffee, Plus } from 'lucide-react'
import type { Product } from '../types'
import { formatCurrency } from '../lib/format'
import { useCart } from '../context/CartContext'

export function ProductCard({ product }: { product: Product }) {
  const { addItem, quantityOf } = useCart()
  const [imageFailed, setImageFailed] = useState(false)
  const inCart = quantityOf(product.id)
  const soldOut = product.stock <= 0

  return (
    <article className="card group flex flex-col overflow-hidden transition duration-300 hover:-translate-y-1 hover:shadow-xl">
      <div className="relative aspect-[4/3] overflow-hidden bg-gradient-to-br from-espresso-800 to-caramel-600">
        {imageFailed ? (
          <div className="flex h-full items-center justify-center text-cream-100" aria-hidden="true">
            <Coffee className="h-14 w-14 opacity-70" />
          </div>
        ) : (
          <img
            src={product.imageUrl}
            alt={`Café ${product.name}`}
            loading="lazy"
            onError={() => setImageFailed(true)}
            className="h-full w-full object-cover transition duration-500 group-hover:scale-105"
          />
        )}
        <span className="absolute left-3 top-3 rounded-full bg-cream-50/95 px-3 py-1 text-xs font-bold uppercase tracking-wide text-espresso-900 shadow-sm">
          Torra {product.roast}
        </span>
        {product.stock <= 5 && !soldOut && (
          <span className="absolute right-3 top-3 rounded-full bg-caramel-500 px-3 py-1 text-xs font-bold text-espresso-900 shadow-sm">
            Últimas unidades
          </span>
        )}
      </div>

      <div className="flex flex-1 flex-col p-5">
        <p className="text-xs font-semibold uppercase tracking-wider text-caramel-600">
          {product.origin}
        </p>
        <h3 className="mt-1 font-display text-2xl font-semibold leading-tight text-espresso-900">
          {product.name}
        </h3>
        <p className="mt-2 line-clamp-2 text-sm leading-relaxed text-espresso-700">
          {product.description}
        </p>
        <p className="mt-3 text-xs font-medium text-espresso-700">
          <span className="font-bold text-espresso-900">Notas:</span> {product.notes}
        </p>

        <div className="mt-5 flex items-end justify-between gap-3 pt-1">
          <div>
            <span className="block text-xs text-espresso-700">250g</span>
            <span className="font-display text-2xl font-semibold text-espresso-900">
              {formatCurrency(product.price)}
            </span>
          </div>
          <button
            type="button"
            className="btn-primary px-4 py-2.5"
            disabled={soldOut}
            onClick={() => addItem(product)}
            aria-label={`Adicionar ${product.name} ao carrinho`}
          >
            <Plus className="h-4 w-4" aria-hidden="true" />
            {soldOut ? 'Esgotado' : inCart > 0 ? `No carrinho (${inCart})` : 'Adicionar'}
          </button>
        </div>
      </div>
    </article>
  )
}
