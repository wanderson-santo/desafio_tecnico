import { describe, expect, it } from 'vitest'
import { render, screen } from '@testing-library/react'
import { StatusBadge } from './StatusBadge'

describe('StatusBadge', () => {
  it.each([
    ['PENDING', 'Aguardando pagamento'],
    ['PAID', 'Pago'],
    ['FAILED', 'Falhou'],
    ['CANCELED', 'Cancelado'],
  ] as const)('renders status %s as %s', (status, label) => {
    render(<StatusBadge status={status} />)
    expect(screen.getByText(label)).toBeInTheDocument()
  })
})
