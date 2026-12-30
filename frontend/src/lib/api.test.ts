import { afterEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError } from './api'
import { clearAuthToken, setAuthToken } from './authToken'

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

describe('api client', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearAuthToken()
  })

  it('builds product query params and returns parsed data', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse([]))
    vi.stubGlobal('fetch', fetchMock)

    await api.listProducts({ search: ' Etiópia ', roast: 'Claro' })

    const [url, options] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('/api/products?search=Eti%C3%B3pia&roast=Claro')
    expect(options.headers).toMatchObject({ Accept: 'application/json' })
  })

  it('throws ApiError with status, code and field errors on 422', async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse(
        {
          title: 'Erro de validação',
          status: 422,
          detail: 'Um ou mais campos estão inválidos.',
          code: 'VALIDATION_ERROR',
          errors: { customerEmail: 'O e-mail informado é inválido' },
        },
        422,
      ),
    )
    vi.stubGlobal('fetch', fetchMock)

    const error = await api
      .createOrder({
        customerName: 'Maria',
        customerEmail: 'invalido',
        shippingAddress: 'Rua A, 123',
        items: [{ productId: 1, quantity: 1 }],
      })
      .catch((err: unknown) => err)

    expect(error).toBeInstanceOf(ApiError)
    const apiError = error as ApiError
    expect(apiError.status).toBe(422)
    expect(apiError.code).toBe('VALIDATION_ERROR')
    expect(apiError.fieldErrors?.customerEmail).toContain('inválido')
  })

  it('maps network failures to a friendly ApiError', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))

    const error = await api.getPayment('abc').catch((err: unknown) => err)

    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).code).toBe('NETWORK_ERROR')
    expect((error as ApiError).status).toBe(0)
  })

  it('posts outcome payload when simulating a payment', async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ id: 'pay-1', status: 'PAID' }))
    vi.stubGlobal('fetch', fetchMock)

    await api.simulatePayment('pay-1', 'PAID')

    const [url, options] = fetchMock.mock.calls[0] as [string, RequestInit]
    expect(url).toBe('/api/payments/pay-1/simulate')
    expect(options.method).toBe('POST')
    expect(options.body).toBe(JSON.stringify({ outcome: 'PAID' }))
  })

  it('sends the admin bearer token only on protected requests', async () => {
    const fetchMock = vi
      .fn()
      .mockImplementation(() =>
        Promise.resolve(
          jsonResponse({ content: [], page: 0, size: 10, totalElements: 0, totalPages: 0, first: true, last: true }),
        ),
      )
    vi.stubGlobal('fetch', fetchMock)
    setAuthToken('jwt-token-123')

    await api.listPayments()
    await api.login({ username: 'admin', password: 'secret' })
    await api.listProducts()

    const [, protectedOptions] = fetchMock.mock.calls[0] as [string, RequestInit]
    const [, loginOptions] = fetchMock.mock.calls[1] as [string, RequestInit]
    const [, publicOptions] = fetchMock.mock.calls[2] as [string, RequestInit]
    expect(protectedOptions.headers).toMatchObject({ Authorization: 'Bearer jwt-token-123' })
    expect(loginOptions.headers).not.toHaveProperty('Authorization')
    expect(publicOptions.headers).not.toHaveProperty('Authorization')
  })
})
