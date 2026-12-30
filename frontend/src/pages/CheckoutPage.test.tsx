import { beforeEach, describe, expect, it, vi } from 'vitest'
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { CartProvider } from '../context/CartContext'
import { ApiError, api } from '../lib/api'
import { CheckoutPage } from './CheckoutPage'

vi.mock('../lib/api', async (importOriginal) => {
  const actual = await importOriginal<typeof import('../lib/api')>()
  return {
    ...actual,
    api: {
      ...actual.api,
      createOrder: vi.fn(),
      initiatePayment: vi.fn(),
    },
  }
})

const cartPayload = JSON.stringify([
  {
    product: {
      id: 1,
      name: 'Aurora Nascente',
      slug: 'aurora-nascente',
      description: 'Café etíope',
      origin: 'Yirgacheffe, Etiópia',
      roast: 'Claro',
      notes: 'Jasmim',
      price: 54.9,
      imageUrl: 'https://example.com/coffee.jpg',
      stock: 10,
    },
    quantity: 2,
  },
])

function renderCheckout() {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  })
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={['/checkout']}>
        <CartProvider>
          <Routes>
            <Route path="/checkout" element={<CheckoutPage />} />
            <Route path="/pagamento/:paymentId" element={<div>Pagamento iniciado</div>} />
          </Routes>
        </CartProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  )
}

describe('CheckoutPage', () => {
  beforeEach(() => {
    window.localStorage.clear()
    window.localStorage.setItem('cafe-aurora-cart-v1', cartPayload)
    vi.clearAllMocks()
  })

  it('shows validation errors and does not call the API with invalid data', async () => {
    const user = userEvent.setup()
    renderCheckout()

    await user.click(screen.getByRole('button', { name: /criar pedido e gerar pix/i }))

    expect(await screen.findByText('Informe seu nome completo')).toBeInTheDocument()
    expect(screen.getByText('Informe seu e-mail')).toBeInTheDocument()
    expect(screen.getByText(/informe o endereço completo/i)).toBeInTheDocument()
    expect(api.createOrder).not.toHaveBeenCalled()
  })

  it('creates the order, initiates Pix payment and navigates to the payment screen', async () => {
    const user = userEvent.setup()
    vi.mocked(api.createOrder).mockResolvedValue({
      id: 'order-1',
      customerName: 'Maria Silva',
      customerEmail: 'maria@email.com',
      shippingAddress: 'Rua das Flores, 123 - São Paulo/SP',
      status: 'PENDING',
      totalAmount: 109.8,
      items: [],
      createdAt: '2026-01-01T10:00:00Z',
      updatedAt: '2026-01-01T10:00:00Z',
    })
    vi.mocked(api.initiatePayment).mockResolvedValue({
      id: 'pay-1',
      orderId: 'order-1',
      customerName: 'Maria Silva',
      customerEmail: 'maria@email.com',
      orderStatus: 'PENDING',
      amount: 109.8,
      status: 'PENDING',
      method: 'PIX',
      provider: 'simulated',
      externalId: 'sim_1',
      qrCode: 'pix-code',
      checkoutUrl: null,
      metadata: null,
      sandbox: true,
      createdAt: '2026-01-01T10:00:00Z',
      updatedAt: '2026-01-01T10:00:00Z',
      paidAt: null,
    })
    renderCheckout()

    await user.type(screen.getByLabelText(/nome completo/i), 'Maria Silva')
    await user.type(screen.getByLabelText(/e-mail/i), 'maria@email.com')
    await user.type(
      screen.getByLabelText(/endereço de entrega/i),
      'Rua das Flores, 123 - São Paulo/SP',
    )
    await user.click(screen.getByRole('button', { name: /criar pedido e gerar pix/i }))

    expect(await screen.findByText('Pagamento iniciado')).toBeInTheDocument()
    expect(api.createOrder).toHaveBeenCalledWith({
      customerName: 'Maria Silva',
      customerEmail: 'maria@email.com',
      shippingAddress: 'Rua das Flores, 123 - São Paulo/SP',
      items: [{ productId: 1, quantity: 2 }],
    })
    expect(api.initiatePayment).toHaveBeenCalledWith('order-1')
  })

  it('shows API error feedback and keeps the cart when order creation fails', async () => {
    const user = userEvent.setup()
    vi.mocked(api.createOrder).mockRejectedValue(
      new ApiError('Estoque insuficiente para o produto.', 422, 'INSUFFICIENT_STOCK'),
    )
    renderCheckout()

    await user.type(screen.getByLabelText(/nome completo/i), 'Maria Silva')
    await user.type(screen.getByLabelText(/e-mail/i), 'maria@email.com')
    await user.type(
      screen.getByLabelText(/endereço de entrega/i),
      'Rua das Flores, 123 - São Paulo/SP',
    )
    await user.click(screen.getByRole('button', { name: /criar pedido e gerar pix/i }))

    expect(await screen.findByText('Estoque insuficiente para o produto.')).toBeInTheDocument()
    expect(screen.getByRole('alert')).toBeInTheDocument()
    expect(api.initiatePayment).not.toHaveBeenCalled()
    expect(window.localStorage.getItem('cafe-aurora-cart-v1')).toContain('Aurora Nascente')
  })
})
