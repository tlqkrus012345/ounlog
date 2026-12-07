import { useEffect, useRef, useState } from 'react'
import { createOrder, type CreatedOrder } from '../../features/order/api'
import {
  getTestPaymentClientKey,
  openPaymentWindow,
} from '../../features/payment/tossPayments'
import { getProducts, type Product } from '../../features/product/api'
import './PurchasePage.css'

type ProductList =
  { status: 'loading' | 'error' } | { status: 'ready'; products: Product[] }

type OrderSubmission =
  | { status: 'idle' | 'creating' | 'orderError' | 'configurationError' }
  | { status: 'paying' | 'paymentError' | 'canceled'; order: CreatedOrder }

const priceFormat = new Intl.NumberFormat('ko-KR')

function PurchasePage() {
  const [list, setList] = useState<ProductList>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const [selected, setSelected] = useState<Product | null>(null)
  const [submission, setSubmission] = useState<OrderSubmission>({
    status: 'idle',
  })
  const activeCheckout = useRef<AbortController | null>(null)
  const pageHeading = useRef<HTMLHeadingElement>(null)
  const detailsHeading = useRef<HTMLHeadingElement>(null)
  const creatingOrder = submission.status === 'creating'
  const paying = submission.status === 'paying'
  const busy = creatingOrder || paying
  const order = 'order' in submission ? submission.order : null

  useEffect(() => {
    const controller = new AbortController()
    void getProducts(controller.signal)
      .then((products) => {
        if (!controller.signal.aborted) setList({ status: 'ready', products })
      })
      .catch(() => {
        if (!controller.signal.aborted) setList({ status: 'error' })
      })
    return () => controller.abort()
  }, [attempt])

  useEffect(() => {
    if (selected) detailsHeading.current?.focus()
  }, [selected])

  useEffect(() => () => activeCheckout.current?.abort(), [])

  async function startCheckout(product: Product) {
    if (activeCheckout.current) return
    const clientKey = getTestPaymentClientKey()
    if (!clientKey) {
      setSubmission({ status: 'configurationError' })
      return
    }

    const controller = new AbortController()
    activeCheckout.current = controller
    let confirmedOrder = order
    try {
      if (!confirmedOrder) {
        setSubmission({ status: 'creating' })
        confirmedOrder = await createOrder(product.productCode)
      }
      controller.signal.throwIfAborted()
      setSubmission({ status: 'paying', order: confirmedOrder })
      await openPaymentWindow(
        clientKey,
        confirmedOrder,
        product.productName,
        controller.signal,
      )
      if (!controller.signal.aborted)
        setSubmission({ status: 'canceled', order: confirmedOrder })
    } catch {
      if (!controller.signal.aborted)
        setSubmission(
          confirmedOrder
            ? { status: 'paymentError', order: confirmedOrder }
            : { status: 'orderError' },
        )
    } finally {
      activeCheckout.current = null
    }
  }

  return (
    <main className="purchase-page" aria-labelledby="purchase-page-title">
      <div className="purchase-page__content">
        <h1 id="purchase-page-title" ref={pageHeading} tabIndex={-1}>
          상품 구매 페이지
        </h1>

        {list.status === 'loading' && (
          <p role="status">상품을 불러오고 있습니다.</p>
        )}
        {list.status === 'error' && (
          <div>
            <p role="alert">상품을 불러오지 못했습니다.</p>
            <button
              type="button"
              className="purchase-page__button"
              onClick={() => {
                setList({ status: 'loading' })
                setAttempt((previous) => previous + 1)
              }}
            >
              다시 시도
            </button>
          </div>
        )}
        {list.status === 'ready' && list.products.length === 0 && (
          <p role="status">등록된 상품이 없습니다.</p>
        )}
        {list.status === 'ready' && list.products.length > 0 && !selected && (
          <ul className="purchase-page__products" aria-label="상품 목록">
            {list.products.map((product) => (
              <li key={product.productCode}>
                <button
                  type="button"
                  className="purchase-page__button"
                  onClick={() => setSelected(product)}
                >
                  {product.productName} 구매
                </button>
              </li>
            ))}
          </ul>
        )}
        {selected && (
          <section className="purchase-card" aria-labelledby="purchase-title">
            <h2 id="purchase-title" ref={detailsHeading} tabIndex={-1}>
              {selected.productName}
            </h2>

            <ul className="purchase-card__features">
              <li>자유 대화</li>
              <li>기능 1</li>
              <li>기능 2</li>
            </ul>

            <dl className="purchase-card__total">
              <dt>총 결제 금액</dt>
              <dd>{priceFormat.format(order?.amount ?? selected.price)}원</dd>
            </dl>

            <button
              type="button"
              className="purchase-page__button purchase-card__button"
              disabled={busy}
              onClick={() => void startCheckout(selected)}
            >
              {creatingOrder
                ? '주문 생성 중'
                : paying
                  ? '결제창 진행 중'
                  : order
                    ? '결제창 다시 열기'
                    : '구매하기'}
            </button>
            {submission.status === 'orderError' && (
              <p className="purchase-card__notice" role="alert">
                주문을 만들지 못했습니다. 다시 시도해 주세요.
              </p>
            )}
            {submission.status === 'configurationError' && (
              <p className="purchase-card__notice" role="alert">
                결제창을 사용할 수 없습니다. 결제 설정을 확인해 주세요.
              </p>
            )}
            {submission.status === 'paymentError' && (
              <p className="purchase-card__notice" role="alert">
                결제창을 열지 못했습니다. 다시 시도해 주세요.
              </p>
            )}
            <p className="purchase-card__notice" role="status">
              {submission.status === 'canceled' && '결제 진행을 취소했습니다. '}
              {order && `주문번호 ${order.orderCode}`}
            </p>
          </section>
        )}
      </div>
      {selected && (
        <button
          type="button"
          className="purchase-page__backdrop"
          aria-label="상품 목록으로 돌아가기"
          disabled={busy}
          onClick={() => {
            setSelected(null)
            setSubmission({ status: 'idle' })
            pageHeading.current?.focus()
          }}
        />
      )}
    </main>
  )
}

export default PurchasePage
