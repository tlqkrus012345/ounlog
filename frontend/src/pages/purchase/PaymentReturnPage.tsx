import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../../features/auth/useAuth'
import {
  readPaymentConfirmation,
  sendPaymentConfirmation,
  type PaymentConfirmationRequest,
} from '../../features/payment/confirmation'
import './PurchasePage.css'

type ConfirmationStatus = Awaited<ReturnType<typeof sendPaymentConfirmation>>

function PaymentConfirmation({
  paymentKey,
  orderId,
  amount,
}: PaymentConfirmationRequest) {
  const request = useRef<Promise<ConfirmationStatus> | null>(null)
  const [status, setStatus] = useState<
    ConfirmationStatus | 'sending' | 'error'
  >('sending')

  useEffect(() => {
    // Reuse the same POST if Strict Mode re-runs this effect.
    request.current ??= sendPaymentConfirmation({ paymentKey, orderId, amount })
    let active = true
    void request.current.then(
      (result) => {
        if (active) setStatus(result)
      },
      () => {
        if (active) setStatus('error')
      },
    )
    return () => {
      active = false
    }
  }, [paymentKey, orderId, amount])

  if (status === 'error')
    return <p role="alert">이 주문의 결제를 확인할 수 없습니다.</p>
  if (status === 'approvalUnavailable')
    return (
      <p role="status">
        결제 인증 결과를 전달했습니다. 결제 승인 기능은 준비 중입니다.
      </p>
    )
  if (status === 'received')
    return <p role="status">결제 인증 결과를 전달했습니다.</p>
  return <p role="status">결제 상태를 확인 중입니다.</p>
}

function PaymentSuccess() {
  const [params] = useSearchParams()
  const auth = useAuth()
  const request = readPaymentConfirmation(params)

  if (!request) return <p role="alert">이 주문의 결제를 확인할 수 없습니다.</p>
  if (auth.status === 'guest' || auth.status === 'reauthRequired')
    return (
      <div>
        <p>결제를 확인하려면 다시 로그인해 주세요.</p>
        <Link to="/login" state={{ recoveryId: null }}>
          로그인
        </Link>
      </div>
    )
  if (auth.status !== 'authenticated' || auth.logoutState !== 'idle')
    return null

  return (
    <PaymentConfirmation
      key={`${auth.epoch}:${params.toString()}`}
      {...request}
    />
  )
}

export default function PaymentReturnPage({
  failed = false,
}: {
  failed?: boolean
}) {
  return (
    <main className="purchase-page" aria-labelledby="payment-return-title">
      <div className="purchase-page__content">
        <h1 id="payment-return-title">
          {failed ? '결제가 중단되었습니다.' : '결제 승인 대기 중'}
        </h1>
        {failed ? (
          <Link to="/purchase">구매 화면으로 돌아가기</Link>
        ) : (
          <PaymentSuccess />
        )}
      </div>
    </main>
  )
}
