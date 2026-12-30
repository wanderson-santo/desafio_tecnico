import { describe, expect, it } from 'vitest'
import { buildOrderPayload } from './checkout'
import { checkoutSchema } from './schemas'
import type { CartItem } from '../types'

const cartItem: CartItem = {
  product: {
    id: 7,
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
}

describe('checkoutSchema', () => {
  it('accepts valid checkout data', () => {
    const result = checkoutSchema.safeParse({
      customerName: 'Maria Silva',
      customerEmail: 'maria@email.com',
      shippingAddress: 'Rua das Flores, 123 - São Paulo/SP',
    })
    expect(result.success).toBe(true)
  })

  it('rejects invalid email and short fields', () => {
    const result = checkoutSchema.safeParse({
      customerName: 'Ma',
      customerEmail: 'email-invalido',
      shippingAddress: 'Rua 1',
    })
    expect(result.success).toBe(false)
    if (!result.success) {
      const fields = result.error.issues.map((issue) => issue.path[0])
      expect(fields).toEqual(expect.arrayContaining(['customerName', 'customerEmail', 'shippingAddress']))
    }
  })
})

describe('buildOrderPayload', () => {
  it('trims customer data and maps cart items to productId/quantity', () => {
    const payload = buildOrderPayload(
      {
        customerName: '  Maria Silva  ',
        customerEmail: '  maria@email.com ',
        shippingAddress: '  Rua das Flores, 123 - São Paulo/SP  ',
      },
      [cartItem],
    )

    expect(payload).toEqual({
      customerName: 'Maria Silva',
      customerEmail: 'maria@email.com',
      shippingAddress: 'Rua das Flores, 123 - São Paulo/SP',
      items: [{ productId: 7, quantity: 2 }],
    })
  })
})
