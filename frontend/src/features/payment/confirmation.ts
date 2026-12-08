import { ApiError } from '../../shared/api/errors'
import { authorizedRequest } from '../auth/authorizedRequest'

export interface PaymentConfirmationRequest {
  paymentKey: string
  orderId: string
  amount: number
}

export function readPaymentConfirmation(
  params: URLSearchParams,
): PaymentConfirmationRequest | null {
  if (
    ['paymentKey', 'orderId', 'amount'].some(
      (key) => params.getAll(key).length !== 1,
    )
  )
    return null

  const paymentKey = params.get('paymentKey')?.trim()
  const orderId = params.get('orderId')
  const rawAmount = params.get('amount') ?? ''
  const amount = Number(rawAmount)
  if (
    !paymentKey ||
    paymentKey.length > 200 ||
    !orderId ||
    !/^[A-Za-z0-9_=-]{6,64}$/.test(orderId) ||
    !/^[1-9]\d*$/.test(rawAmount) ||
    amount > 2_147_483_647
  )
    return null

  return { paymentKey, orderId, amount }
}

export async function sendPaymentConfirmation(
  request: PaymentConfirmationRequest,
): Promise<'received' | 'approvalUnavailable'> {
  try {
    await authorizedRequest('/v1/payments/confirm', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(request),
      validate: (value): value is Record<string, unknown> | undefined =>
        value === undefined ||
        (typeof value === 'object' && value !== null && !Array.isArray(value)),
    })
    return 'received'
  } catch (error) {
    if (
      error instanceof ApiError &&
      error.status === 501 &&
      error.code === 'PAYMENT_CONFIRMATION_NOT_IMPLEMENTED'
    )
      return 'approvalUnavailable'
    throw error
  }
}
