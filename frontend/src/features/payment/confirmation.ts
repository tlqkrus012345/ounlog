import { InvalidApiResponseError } from '../../shared/api/errors'
import { authorizedRequest } from '../auth/authorizedRequest'

export interface PaymentConfirmationRequest {
  paymentKey: string
  orderId: string
  amount: number
}

export interface PaymentConfirmationResult {
  orderId: string
  amount: number
  status: 'PAID' | 'PENDING' | 'FAILED'
  approvedAt: string | null
  paymentMode: 'TEST' | 'LIVE'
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
): Promise<PaymentConfirmationResult> {
  const { data, status } = await authorizedRequest('/v1/payments/confirm', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
    timeoutMs: 15_000,
    validate: (value): value is PaymentConfirmationResult =>
      typeof value === 'object' &&
      value !== null &&
      'orderId' in value &&
      value.orderId === request.orderId &&
      'amount' in value &&
      value.amount === request.amount &&
      'paymentMode' in value &&
      (value.paymentMode === 'TEST' || value.paymentMode === 'LIVE') &&
      'status' in value &&
      'approvedAt' in value &&
      (value.status === 'PAID'
        ? typeof value.approvedAt === 'string' &&
          Number.isFinite(Date.parse(value.approvedAt))
        : (value.status === 'PENDING' || value.status === 'FAILED') &&
          value.approvedAt === null),
  })
  if (status !== (data.status === 'PENDING' ? 202 : 200))
    throw new InvalidApiResponseError()
  return data
}
