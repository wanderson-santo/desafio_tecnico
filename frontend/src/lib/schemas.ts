import { z } from 'zod'

export const checkoutSchema = z.object({
  customerName: z
    .string()
    .trim()
    .min(3, 'Informe seu nome completo')
    .max(150, 'O nome deve ter no máximo 150 caracteres'),
  customerEmail: z
    .string()
    .trim()
    .min(1, 'Informe seu e-mail')
    .email('Informe um e-mail válido')
    .max(180, 'O e-mail deve ter no máximo 180 caracteres'),
  shippingAddress: z
    .string()
    .trim()
    .min(10, 'Informe o endereço completo (rua, número, cidade/UF)')
    .max(500, 'O endereço deve ter no máximo 500 caracteres'),
})

export type CheckoutFormValues = z.infer<typeof checkoutSchema>

export const loginSchema = z.object({
  username: z.string().trim().min(1, 'Informe o usuário').max(100, 'Usuário muito longo'),
  password: z.string().min(1, 'Informe a senha').max(200, 'Senha muito longa'),
})

export type LoginFormValues = z.infer<typeof loginSchema>
