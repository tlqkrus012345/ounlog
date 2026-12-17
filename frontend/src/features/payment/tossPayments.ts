import { ANONYMOUS, loadTossPayments } from '@tosspayments/tosspayments-sdk'
import type { CreatedOrder } from '../order/api'

export const PAYMENT_SUCCESS_PATH = '/purchase/success'
export const PAYMENT_FAIL_PATH = '/purchase/fail'

export function isPaymentCancellationCode(code: unknown): boolean {
  return code === 'USER_CANCEL' || code === 'PAY_PROCESS_CANCELED'
}

function isUserCancel(error: unknown): boolean {
  return (
    typeof error === 'object' &&
    error !== null &&
    'code' in error &&
    isPaymentCancellationCode(error.code)
  )
}

export async function openPaymentWindow(
  order: CreatedOrder,
  productName: string,
  signal: AbortSignal,
): Promise<void> {
  const orderName = productName.slice(0, 100)
  const { origin } = window.location
  const tossPayments = await loadTossPayments(order.clientKey)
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
