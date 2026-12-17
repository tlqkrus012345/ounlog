import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useAuth } from '../../features/auth/useAuth'
import {
  readPaymentConfirmation,
  sendPaymentConfirmation,
  type PaymentConfirmationRequest,
  type PaymentConfirmationResult,
} from '../../features/payment/confirmation'
import { isPaymentCancellationCode } from '../../features/payment/tossPayments'
import { ApiError } from '../../shared/api/errors'
import './PurchasePage.css'

type ConfirmationView =
  | { status: 'sending' | 'pending' | 'invalid' | 'failed' }
  | { status: 'paid'; order: PaymentConfirmationResult }

const priceFormat = new Intl.NumberFormat('ko-KR')

function PaymentConfirmation({
  paymentKey,
  orderId,
  amount,
}: PaymentConfirmationRequest) {
  const request = useRef<Promise<PaymentConfirmationResult> | null>(null)
  const [view, setView] = useState<ConfirmationView>({ status: 'sending' })
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    // Reuse the same POST if Strict Mode re-runs this effect.
    request.current ??= sendPaymentConfirmation({ paymentKey, orderId, amount })
    let active = true
    void request.current.then(
      (order) => {
        if (!active) return
        if (order.status === 'PAID') setView({ status: 'paid', order })
        else
          setView({ status: order.status === 'FAILED' ? 'failed' : 'pending' })
      },
      (error: unknown) => {
        if (!active) return
        const invalid =
          error instanceof ApiError && [400, 404, 409].includes(error.status)
        setView({ status: invalid ? 'invalid' : 'pending' })
      },
    )
    return () => {
      active = false
    }
  }, [paymentKey, orderId, amount, attempt])

  if (view.status === 'invalid')
    return <p role="alert">이 주문의 결제를 확인할 수 없습니다.</p>
  if (view.status === 'failed')
    return (
      <section className="purchase-card">
        <p role="alert">결제에 실패했습니다.</p>
        <Link to="/purchase">구매 화면으로 돌아가기</Link>
      </section>
    )
  if (view.status === 'paid')
    return (
      <section
        className="purchase-card"
        aria-labelledby="payment-complete-title"
      >
        <h2 id="payment-complete-title">
          {view.order.paymentMode === 'TEST'
            ? '테스트 결제가 완료되었습니다.'
            : '결제가 완료되었습니다.'}
        </h2>
        <p>주문번호 {view.order.orderId}</p>
        <dl className="purchase-card__total">
          <dt>결제 금액</dt>
          <dd>{priceFormat.format(view.order.amount)}원</dd>
        </dl>
        <Link to="/entry">서비스로 돌아가기</Link>
      </section>
    )
  if (view.status === 'pending')
    return (
      <div>
        <p role="status">결제 상태를 확인 중입니다.</p>
        <button
          className="purchase-page__button"
          type="button"
          onClick={() => {
            request.current = null
            setView({ status: 'sending' })
            setAttempt((previous) => previous + 1)
          }}
        >
          결제 상태 다시 확인
        </button>
      </div>
    )
  return <p role="status">결제 상태를 확인 중입니다.</p>
}

function PaymentSuccess({ params }: { params: URLSearchParams }) {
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

function getPaymentFailureTitle(code: string | null): string {
  if (isPaymentCancellationCode(code)) return '결제 진행을 취소했습니다.'

  switch (code) {
    case 'REJECT_CARD_COMPANY':
      return '카드 인증에 실패했습니다. 다시 시도해 주세요.'
    case 'PAY_PROCESS_ABORTED':
      return '결제 중 오류가 발생했습니다. 다시 시도해 주세요.'
    default:
      return '결제가 중단되었습니다.'
  }
}

export default function PaymentReturnPage({
  failed = false,
}: {
  failed?: boolean
}) {
  const [params] = useSearchParams()
  const title = failed ? getPaymentFailureTitle(params.get('code')) : '결제 결과'

  return (
    <main className="purchase-page" aria-labelledby="payment-return-title">
      <div className="purchase-page__content">
        <h1 id="payment-return-title">{title}</h1>
        {failed ? (
          <Link to="/purchase">구매 화면으로 돌아가기</Link>
        ) : (
          <PaymentSuccess params={params} />
        )}
      </div>
    </main>
  )
}
