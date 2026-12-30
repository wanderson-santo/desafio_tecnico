import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { Coffee, LogIn, LogOut, ReceiptText, ShoppingBag, UserRound } from 'lucide-react'
import { useAuth } from '../context/AuthContext'
import { useCart } from '../context/CartContext'
import { CartDrawer } from './CartDrawer'

export function Layout() {
  const { totalItems, openCart } = useCart()
  const { user, isAuthenticated, logout } = useAuth()
  const navigate = useNavigate()

  function handleLogout() {
    logout()
    navigate('/')
  }

  const navClass = ({ isActive }: { isActive: boolean }) =>
    `rounded-full px-4 py-2 text-sm font-semibold transition ${
      isActive ? 'bg-espresso-900 text-cream-50' : 'text-espresso-700 hover:bg-cream-100 hover:text-espresso-900'
    }`

  return (
    <div className="flex min-h-screen flex-col">
      <a
        href="#conteudo"
        className="sr-only focus:not-sr-only focus:fixed focus:left-4 focus:top-4 focus:z-[60] focus:rounded-full focus:bg-espresso-900 focus:px-4 focus:py-2 focus:text-cream-50"
      >
        Pular para o conteúdo
      </a>

      <header className="sticky top-0 z-40 border-b border-espresso-900/10 bg-cream-50/90 backdrop-blur-md">
        <div className="container-page flex h-16 items-center justify-between gap-3">
          <Link to="/" className="flex items-center gap-2.5" aria-label="Café Aurora — página inicial">
            <span className="flex h-10 w-10 items-center justify-center rounded-2xl bg-espresso-900 text-caramel-400">
              <Coffee className="h-5 w-5" aria-hidden="true" />
            </span>
            <span className="leading-tight">
              <span className="block font-display text-xl font-semibold tracking-tight">Café Aurora</span>
              <span className="hidden text-[11px] font-semibold uppercase tracking-[0.18em] text-caramel-600 sm:block">
                cafés especiais
              </span>
            </span>
          </Link>

          <nav className="flex items-center gap-1 sm:gap-2" aria-label="Navegação principal">
            <NavLink to="/" end className={navClass}>
              Catálogo
            </NavLink>
            <NavLink to="/transacoes" className={navClass}>
              <span className="flex items-center gap-1.5">
                <ReceiptText className="h-4 w-4" aria-hidden="true" />
                <span className="hidden sm:inline">Transações</span>
                <span className="sm:hidden">Histórico</span>
              </span>
            </NavLink>

            {isAuthenticated ? (
              <div className="flex items-center gap-1 rounded-full border border-espresso-900/15 bg-white pl-1 pr-1 sm:gap-2">
                <span className="hidden items-center gap-1.5 pl-2 text-xs font-semibold text-espresso-700 md:flex">
                  <UserRound className="h-3.5 w-3.5" aria-hidden="true" />
                  {user?.username}
                </span>
                <button
                  type="button"
                  onClick={handleLogout}
                  className="flex items-center gap-1.5 rounded-full px-3 py-2 text-xs font-semibold text-espresso-700 transition hover:bg-cream-100 hover:text-espresso-900"
                  aria-label="Sair da área administrativa"
                  title="Sair"
                >
                  <LogOut className="h-4 w-4" aria-hidden="true" />
                  <span className="hidden sm:inline">Sair</span>
                </button>
              </div>
            ) : (
              <NavLink
                to="/login"
                className="flex items-center gap-1.5 rounded-full px-3 py-2 text-sm font-semibold text-espresso-700 transition hover:bg-cream-100 hover:text-espresso-900"
              >
                <LogIn className="h-4 w-4" aria-hidden="true" />
                <span className="hidden sm:inline">Admin</span>
                <span className="sr-only sm:hidden">Entrar como administrador</span>
              </NavLink>
            )}

            <button
              type="button"
              className="relative ml-1 flex h-10 w-10 items-center justify-center rounded-full bg-espresso-900 text-cream-50 transition hover:bg-espresso-800"
              onClick={openCart}
              aria-label={`Abrir carrinho (${totalItems} ${totalItems === 1 ? 'item' : 'itens'})`}
            >
              <ShoppingBag className="h-5 w-5" aria-hidden="true" />
              {totalItems > 0 && (
                <span className="absolute -right-1 -top-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-caramel-500 px-1 text-[11px] font-bold text-espresso-900">
                  {totalItems > 99 ? '99+' : totalItems}
                </span>
              )}
            </button>
          </nav>
        </div>
      </header>

      <main id="conteudo" className="flex-1">
        <Outlet />
      </main>

      <footer className="mt-16 border-t border-espresso-900/10 bg-espresso-900 text-cream-100">
        <div className="container-page flex flex-col gap-4 py-8 sm:flex-row sm:items-center sm:justify-between">
          <div className="flex items-center gap-2.5">
            <Coffee className="h-5 w-5 text-caramel-400" aria-hidden="true" />
            <span className="font-display text-lg font-semibold">Café Aurora</span>
          </div>
          <p className="max-w-xl text-sm text-cream-200/80">
            Cafés especiais torrados com cuidado. Projeto de desafio técnico — pagamentos processados em ambiente
            sandbox, sem transações reais.
          </p>
        </div>
      </footer>

      <CartDrawer />
    </div>
  )
}
