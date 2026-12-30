import { Link } from 'react-router-dom'
import { Coffee } from 'lucide-react'

export function NotFoundPage() {
  return (
    <div className="container-page py-20">
      <div className="card mx-auto max-w-lg px-6 py-12 text-center">
        <span className="mx-auto flex h-14 w-14 items-center justify-center rounded-full bg-cream-100 text-espresso-700">
          <Coffee className="h-7 w-7" aria-hidden="true" />
        </span>
        <p className="mt-4 text-xs font-bold uppercase tracking-[0.2em] text-caramel-600">Erro 404</p>
        <h1 className="mt-1 font-display text-3xl font-semibold">Página não encontrada</h1>
        <p className="mt-2 text-sm text-espresso-700">
          O endereço que você tentou acessar não existe ou foi movido.
        </p>
        <Link to="/" className="btn-primary mt-6">
          Voltar ao catálogo
        </Link>
      </div>
    </div>
  )
}
