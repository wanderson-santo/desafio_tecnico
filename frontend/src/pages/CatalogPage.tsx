import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Coffee, Search, SlidersHorizontal, Sparkles, X } from 'lucide-react'
import { api } from '../lib/api'
import { ROAST_OPTIONS } from '../lib/format'
import { useDebouncedValue } from '../hooks/useDebouncedValue'
import { ProductCard } from '../components/ProductCard'
import { EmptyState, ErrorState, LoadingState } from '../components/States'

export function CatalogPage() {
  const [search, setSearch] = useState('')
  const [roast, setRoast] = useState<string | null>(null)
  const debouncedSearch = useDebouncedValue(search, 350)

  const productsQuery = useQuery({
    queryKey: ['products', debouncedSearch, roast],
    queryFn: () => api.listProducts({ search: debouncedSearch, roast: roast ?? undefined }),
  })

  const products = productsQuery.data ?? []
  const hasFilters = search.trim().length > 0 || roast !== null

  function clearFilters() {
    setSearch('')
    setRoast(null)
  }

  return (
    <div>
      <section className="relative overflow-hidden border-b border-espresso-900/10 bg-espresso-900 text-cream-50">
        <div
          className="pointer-events-none absolute inset-0 opacity-40"
          style={{
            backgroundImage:
              'radial-gradient(circle at 15% 20%, rgba(217,160,102,0.55), transparent 45%), radial-gradient(circle at 85% 30%, rgba(95,111,82,0.6), transparent 50%)',
          }}
          aria-hidden="true"
        />
        <div className="container-page relative grid gap-8 py-14 sm:py-20 lg:grid-cols-[1.1fr_0.9fr] lg:items-center">
          <div className="animate-fade-up">
            <span className="inline-flex items-center gap-2 rounded-full border border-caramel-400/40 bg-caramel-400/10 px-3 py-1 text-xs font-semibold uppercase tracking-[0.16em] text-caramel-400">
              <Sparkles className="h-3.5 w-3.5" aria-hidden="true" />
              Torra artesanal semanal
            </span>
            <h1 className="mt-5 max-w-2xl font-display text-4xl font-semibold leading-[1.1] sm:text-5xl lg:text-6xl">
              Cafés especiais com origem, história e um Pix no fim.
            </h1>
            <p className="mt-5 max-w-xl text-base leading-relaxed text-cream-200/80">
              Grãos selecionados de pequenos produtores, torrados em lotes pequenos. Escolha seus favoritos,
              finalize o pedido e pague com Pix acompanhando tudo em tempo real.
            </p>
            <div className="mt-7 flex flex-wrap items-center gap-3 text-sm text-cream-200/80">
              <span className="flex items-center gap-2 rounded-full border border-cream-50/15 px-3 py-1.5">
                <Coffee className="h-4 w-4 text-caramel-400" aria-hidden="true" />
                Torra fresca
              </span>
              <span className="flex items-center gap-2 rounded-full border border-cream-50/15 px-3 py-1.5">
                <Sparkles className="h-4 w-4 text-caramel-400" aria-hidden="true" />
                Origem rastreável
              </span>
            </div>
          </div>

          <div className="relative hidden lg:block" aria-hidden="true">
            <div className="card overflow-hidden border-cream-50/10 bg-white/10 p-3 backdrop-blur">
              <img
                src="https://images.unsplash.com/photo-1447933601403-0c6688de566e?auto=format&fit=crop&w=1000&q=80"
                alt=""
                className="h-72 w-full rounded-2xl object-cover"
              />
            </div>
          </div>
        </div>
      </section>

      <section className="container-page py-10 sm:py-14" aria-labelledby="catalogo-titulo">
        <div className="flex flex-col gap-6">
          <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
            <div>
              <p className="text-xs font-bold uppercase tracking-[0.18em] text-caramel-600">Nossa seleção</p>
              <h2 id="catalogo-titulo" className="mt-1 font-display text-3xl font-semibold sm:text-4xl">
                Escolha o seu café
              </h2>
            </div>
            {productsQuery.isSuccess && (
              <p className="text-sm text-espresso-700" aria-live="polite">
                {products.length} {products.length === 1 ? 'café encontrado' : 'cafés encontrados'}
              </p>
            )}
          </div>

          <div className="card flex flex-col gap-4 p-4 sm:p-5 lg:flex-row lg:items-center lg:justify-between">
            <div className="relative w-full lg:max-w-md">
              <Search
                className="pointer-events-none absolute left-4 top-1/2 h-4 w-4 -translate-y-1/2 text-espresso-700/60"
                aria-hidden="true"
              />
              <label htmlFor="busca-produtos" className="sr-only">
                Buscar cafés por nome, origem ou notas
              </label>
              <input
                id="busca-produtos"
                type="search"
                value={search}
                onChange={(event) => setSearch(event.target.value)}
                placeholder="Buscar por nome, origem ou notas..."
                className="field-input w-full rounded-full py-2.5 pl-11 pr-10"
              />
              {search && (
                <button
                  type="button"
                  onClick={() => setSearch('')}
                  className="absolute right-3 top-1/2 -translate-y-1/2 rounded-full p-1.5 text-espresso-700 transition hover:bg-cream-100"
                  aria-label="Limpar busca"
                >
                  <X className="h-4 w-4" aria-hidden="true" />
                </button>
              )}
            </div>

            <div className="flex flex-wrap items-center gap-2" role="group" aria-label="Filtrar por torra">
              <span className="mr-1 flex items-center gap-1.5 text-sm font-semibold text-espresso-700">
                <SlidersHorizontal className="h-4 w-4" aria-hidden="true" />
                Torra:
              </span>
              <button
                type="button"
                onClick={() => setRoast(null)}
                aria-pressed={roast === null}
                className={`rounded-full px-4 py-2 text-sm font-semibold transition ${
                  roast === null
                    ? 'bg-espresso-900 text-cream-50'
                    : 'border border-espresso-900/15 bg-white text-espresso-700 hover:border-espresso-900/30'
                }`}
              >
                Todas
              </button>
              {ROAST_OPTIONS.map((option) => (
                <button
                  key={option}
                  type="button"
                  onClick={() => setRoast(option)}
                  aria-pressed={roast === option}
                  className={`rounded-full px-4 py-2 text-sm font-semibold transition ${
                    roast === option
                      ? 'bg-espresso-900 text-cream-50'
                      : 'border border-espresso-900/15 bg-white text-espresso-700 hover:border-espresso-900/30'
                  }`}
                >
                  {option}
                </button>
              ))}
            </div>
          </div>

          {productsQuery.isPending && <LoadingState label="Buscando os melhores grãos..." />}

          {productsQuery.isError && (
            <ErrorState
              title="Não foi possível carregar o catálogo"
              message={productsQuery.error.message}
              onRetry={() => void productsQuery.refetch()}
            />
          )}

          {productsQuery.isSuccess && products.length === 0 && (
            <EmptyState
              icon={<Coffee className="h-6 w-6" aria-hidden="true" />}
              title="Nenhum café encontrado"
              description="Tente ajustar a busca ou os filtros de torra para encontrar outras opções deliciosas."
              action={
                hasFilters ? (
                  <button type="button" className="btn-secondary" onClick={clearFilters}>
                    Limpar filtros
                  </button>
                ) : undefined
              }
            />
          )}

          {productsQuery.isSuccess && products.length > 0 && (
            <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
              {products.map((product) => (
                <ProductCard key={product.id} product={product} />
              ))}
            </div>
          )}
        </div>
      </section>
    </div>
  )
}
