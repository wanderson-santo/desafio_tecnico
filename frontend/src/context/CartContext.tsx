import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import type { CartItem, Product } from '../types'

const STORAGE_KEY = 'cafe-aurora-cart-v1'

interface CartContextValue {
  items: CartItem[]
  totalItems: number
  totalPrice: number
  isCartOpen: boolean
  openCart: () => void
  closeCart: () => void
  addItem: (product: Product, quantity?: number) => void
  increment: (productId: number) => void
  decrement: (productId: number) => void
  removeItem: (productId: number) => void
  clearCart: () => void
  quantityOf: (productId: number) => number
}

const CartContext = createContext<CartContextValue | null>(null)

function loadInitialCart(): CartItem[] {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) return []
    const parsed = JSON.parse(raw) as unknown
    if (!Array.isArray(parsed)) return []
    return parsed.filter(
      (entry): entry is CartItem =>
        typeof entry === 'object' &&
        entry !== null &&
        'product' in entry &&
        'quantity' in entry &&
        typeof (entry as CartItem).quantity === 'number' &&
        (entry as CartItem).quantity > 0,
    )
  } catch {
    return []
  }
}

export function CartProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<CartItem[]>(loadInitialCart)
  const [isCartOpen, setIsCartOpen] = useState(false)

  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(items))
    } catch {
      // localStorage indisponível (modo privado etc.) — segue apenas em memória
    }
  }, [items])

  const addItem = useCallback((product: Product, quantity = 1) => {
    setItems((current) => {
      const existing = current.find((item) => item.product.id === product.id)
      const max = Math.min(product.stock, 99)
      if (existing) {
        const nextQuantity = Math.min(existing.quantity + quantity, max)
        return current.map((item) =>
          item.product.id === product.id ? { ...item, product, quantity: nextQuantity } : item,
        )
      }
      if (max <= 0) return current
      return [...current, { product, quantity: Math.min(quantity, max) }]
    })
    setIsCartOpen(true)
  }, [])

  const increment = useCallback((productId: number) => {
    setItems((current) =>
      current.map((item) => {
        if (item.product.id !== productId) return item
        const max = Math.min(item.product.stock, 99)
        return { ...item, quantity: Math.min(item.quantity + 1, max) }
      }),
    )
  }, [])

  const decrement = useCallback((productId: number) => {
    setItems((current) =>
      current
        .map((item) =>
          item.product.id === productId ? { ...item, quantity: item.quantity - 1 } : item,
        )
        .filter((item) => item.quantity > 0),
    )
  }, [])

  const removeItem = useCallback((productId: number) => {
    setItems((current) => current.filter((item) => item.product.id !== productId))
  }, [])

  const clearCart = useCallback(() => setItems([]), [])

  const openCart = useCallback(() => setIsCartOpen(true), [])
  const closeCart = useCallback(() => setIsCartOpen(false), [])

  const totalItems = useMemo(
    () => items.reduce((total, item) => total + item.quantity, 0),
    [items],
  )

  const totalPrice = useMemo(
    () => items.reduce((total, item) => total + item.product.price * item.quantity, 0),
    [items],
  )

  const quantityOf = useCallback(
    (productId: number) => items.find((item) => item.product.id === productId)?.quantity ?? 0,
    [items],
  )

  const value = useMemo<CartContextValue>(
    () => ({
      items,
      totalItems,
      totalPrice,
      isCartOpen,
      openCart,
      closeCart,
      addItem,
      increment,
      decrement,
      removeItem,
      clearCart,
      quantityOf,
    }),
    [
      items,
      totalItems,
      totalPrice,
      isCartOpen,
      openCart,
      closeCart,
      addItem,
      increment,
      decrement,
      removeItem,
      clearCart,
      quantityOf,
    ],
  )

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

export function useCart(): CartContextValue {
  const context = useContext(CartContext)
  if (!context) {
    throw new Error('useCart deve ser usado dentro de <CartProvider>')
  }
  return context
}
