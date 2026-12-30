export type PaymentStatus = 'PENDING' | 'PAID' | 'FAILED' | 'CANCELED'

export type OrderStatus = PaymentStatus

export interface Product {
  id: number
  name: string
  slug: string
  description: string
  origin: string
  roast: string
  notes: string
  price: number
  imageUrl: string
  stock: number
}

export interface OrderItem {
  productId: number
  productName: string
  unitPrice: number
  quantity: number
  subtotal: number
}

export interface Order {
  id: string
  customerName: string
  customerEmail: string
  shippingAddress: string
  status: OrderStatus
  totalAmount: number
  items: OrderItem[]
  createdAt: string
  updatedAt: string
}

export interface CreateOrderPayload {
  customerName: string
  customerEmail: string
  shippingAddress: string
  items: Array<{ productId: number; quantity: number }>
}

export interface Payment {
  id: string
  orderId: string
  customerName: string
  customerEmail: string
  orderStatus: OrderStatus
  amount: number
  status: PaymentStatus
  method: string
  provider: string
  externalId: string
  qrCode: string | null
  checkoutUrl: string | null
  metadata: Record<string, unknown> | null
  sandbox: boolean
  createdAt: string
  updatedAt: string
  paidAt: string | null
}

export interface PaymentSummary {
  id: string
  orderId: string
  customerName: string
  customerEmail: string
  orderStatus: OrderStatus
  amount: number
  status: PaymentStatus
  method: string
  provider: string
  createdAt: string
  updatedAt: string
  paidAt: string | null
}

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
  first: boolean
  last: boolean
}

export interface LoginPayload {
  username: string
  password: string
}

export interface LoginResponse {
  accessToken: string
  tokenType: string
  expiresIn: number
  username: string
}

export interface AuthUser {
  username: string
  roles: string[]
}

export interface ProblemDetail {
  type?: string
  title?: string
  status?: number
  detail?: string
  instance?: string
  code?: string
  errors?: Record<string, string>
}

export interface CartItem {
  product: Product
  quantity: number
}
