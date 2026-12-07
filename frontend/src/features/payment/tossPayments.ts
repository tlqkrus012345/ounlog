import { ANONYMOUS, loadTossPayments } from '@tosspayments/tosspayments-sdk'
import type { CreatedOrder } from '../order/api'

export const PAYMENT_SUCCESS_PATH = '/purchase/success'
export const PAYMENT_FAIL_PATH = '/purchase/fail'

export function getTestPaymentClientKey(): string | undefined {
  const clientKey = import.meta.env.VITE_TOSS_PAYMENTS_CLIENT_KEY?.trim()
  return clientKey?.startsWith('test_gck_') ? clientKey : undefined
}

function isUserCancel(error: unknown): boolean {
  return (
    typeof error === 'object' &&
    error !== null &&
    'code' in error &&
    error.code === 'USER_CANCEL'
  )
}

export async function openPaymentWindow(
  clientKey: string,
  order: CreatedOrder,
  productName: string,
  signal: AbortSignal,
): Promise<void> {
  const orderName = productName.slice(0, 100)
  const { origin } = window.location
  const tossPayments = await loadTossPayments(clientKey)
  signal.throwIfAborted()
  const widgets = tossPayments.widgets({ customerKey: ANONYMOUS })
  await widgets.setAmount({ currency: 'KRW', value: order.amount })
  signal.throwIfAborted()

  try {
    const paymentWindow = await widgets.renderPaymentWindow({ orderName })
    try {
      signal.throwIfAborted()
      await new Promise<void>((resolve, reject) => {
        let requested = false
        const finish = () => {
          requested = true
          signal.removeEventListener('abort', finish)
          resolve()
        }
        const fail = (error: unknown) => {
          requested = true
          signal.removeEventListener('abort', finish)
          reject(error)
        }

        signal.addEventListener('abort', finish, { once: true })
        try {
          paymentWindow.on('cancel', async () => finish())
          paymentWindow.on('paymentRequest', async () => {
            if (requested) return
            requested = true
            try {
              await widgets.requestPayment({
                orderId: order.orderCode,
                orderName,
                successUrl: new URL(PAYMENT_SUCCESS_PATH, origin).href,
                failUrl: new URL(PAYMENT_FAIL_PATH, origin).href,
              })
            } catch (error) {
              fail(error)
            }
          })
        } catch (error) {
          fail(error)
        }
      })
    } finally {
      await paymentWindow.destroy().catch(() => undefined)
    }
  } catch (error) {
    if (!isUserCancel(error)) throw error
  }
}
