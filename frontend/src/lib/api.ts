import { getAuthToken } from './authToken'
import type {
  AuthUser,
  CreateOrderPayload,
  LoginPayload,
  LoginResponse,
  Order,
  PageResponse,
  Payment,
  PaymentStatus,
  PaymentSummary,
  ProblemDetail,
  Product,
} from '../types'

const API_BASE = (import.meta.env.VITE_API_URL ?? '/api').replace(/\/$/, '')

export class ApiError extends Error {
  status: number
  code?: string
  fieldErrors?: Record<string, string>

  constructor(message: string, status: number, code?: string, fieldErrors?: Record<string, string>) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

interface RequestOptions extends RequestInit {
  /** Envia o token JWT da sessão administrativa no header Authorization. */
  auth?: boolean
}

async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const { auth, ...fetchOptions } = options
  const token = auth ? getAuthToken() : null
  let response: Response
  try {
    response = await fetch(`${API_BASE}${path}`, {
      ...fetchOptions,
      headers: {
        Accept: 'application/json',
        ...(fetchOptions.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...fetchOptions.headers,
      },
    })
  } catch {
    throw new ApiError(
      'Não foi possível conectar à API. Verifique se o servidor está em execução.',
      0,
      'NETWORK_ERROR',
    )
  }

  if (!response.ok) {
    let problem: ProblemDetail | null = null
    try {
      problem = (await response.json()) as ProblemDetail
    } catch {
      problem = null
    }
    throw new ApiError(
      problem?.detail ?? `Erro inesperado (HTTP ${response.status}).`,
      response.status,
      problem?.code,
      problem?.errors,
    )
  }

  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export const api = {
  listProducts(params: { search?: string; roast?: string } = {}) {
    const query = new URLSearchParams()
    if (params.search?.trim()) query.set('search', params.search.trim())
    if (params.roast?.trim()) query.set('roast', params.roast.trim())
    const suffix = query.toString() ? `?${query.toString()}` : ''
    return request<Product[]>(`/products${suffix}`)
  },

  getProduct(id: number) {
    return request<Product>(`/products/${id}`)
  },

  createOrder(payload: CreateOrderPayload) {
    return request<Order>('/orders', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  getOrder(id: string) {
    return request<Order>(`/orders/${id}`)
  },

  initiatePayment(orderId: string) {
    return request<Payment>(`/orders/${orderId}/payments`, { method: 'POST' })
  },

  getPayment(id: string) {
    return request<Payment>(`/payments/${id}`)
  },

  login(payload: LoginPayload) {
    return request<LoginResponse>('/auth/login', {
      method: 'POST',
      body: JSON.stringify(payload),
    })
  },

  me() {
    return request<AuthUser>('/auth/me', { auth: true })
  },

  listPayments(params: { status?: PaymentStatus; page?: number; size?: number } = {}) {
    const query = new URLSearchParams()
    if (params.status) query.set('status', params.status)
    if (params.page !== undefined) query.set('page', String(params.page))
    if (params.size !== undefined) query.set('size', String(params.size))
    const suffix = query.toString() ? `?${query.toString()}` : ''
    return request<PageResponse<PaymentSummary>>(`/payments${suffix}`, { auth: true })
  },

  simulatePayment(id: string, outcome: Exclude<PaymentStatus, 'PENDING'>) {
    return request<Payment>(`/payments/${id}/simulate`, {
      method: 'POST',
      body: JSON.stringify({ outcome }),
      auth: true,
    })
  },
}
