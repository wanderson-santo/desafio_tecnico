import { describe, expect, it } from 'vitest'
import { formatCurrency, formatDateTime, statusLabel } from './format'

describe('format helpers', () => {
  it('formats BRL currency in pt-BR', () => {
    const formatted = formatCurrency(109.8)
    expect(formatted).toContain('109,80')
    expect(formatted.replace(/\s/g, ' ')).toContain('R$')
  })

  it('returns an em dash for missing or invalid dates', () => {
    expect(formatDateTime(null)).toBe('—')
    expect(formatDateTime(undefined)).toBe('—')
    expect(formatDateTime('not-a-date')).toBe('—')
  })

  it('formats a valid ISO date', () => {
    expect(formatDateTime('2026-01-15T12:30:00Z')).not.toBe('—')
  })

  it('maps statuses to Portuguese labels', () => {
    expect(statusLabel('PENDING')).toBe('Aguardando pagamento')
    expect(statusLabel('PAID')).toBe('Pago')
    expect(statusLabel('FAILED')).toBe('Falhou')
    expect(statusLabel('CANCELED')).toBe('Cancelado')
  })
})
