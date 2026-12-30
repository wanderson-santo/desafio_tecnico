import type { CartItem, CreateOrderPayload } from '../types'
import type { CheckoutFormValues } from './schemas'

export function buildOrderPayload(values: CheckoutFormValues, items: CartItem[]): CreateOrderPayload {
  return {
    customerName: values.customerName.trim(),
    customerEmail: values.customerEmail.trim(),
    shippingAddress: values.shippingAddress.trim(),
    items: items.map((item) => ({
      productId: item.product.id,
      quantity: item.quantity,
    })),
  }
}
