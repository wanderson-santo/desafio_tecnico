import '@testing-library/jest-dom/vitest'
import { vi } from 'vitest'

if (!window.scrollTo) {
  window.scrollTo = vi.fn()
}
Object.defineProperty(window, 'scrollTo', { value: vi.fn(), writable: true })
