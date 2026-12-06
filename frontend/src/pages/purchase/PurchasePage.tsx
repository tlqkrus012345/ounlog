import { useEffect, useRef, useState } from 'react'
import './PurchasePage.css'

function PurchasePage() {
  const [step, setStep] = useState<'selection' | 'details' | 'unavailable'>(
    'selection',
  )
  const detailsHeading = useRef<HTMLHeadingElement>(null)

  useEffect(() => {
    if (step === 'details') detailsHeading.current?.focus()
  }, [step])

  return (
    <main className="purchase-page" aria-labelledby="purchase-page-title">
      <div className="purchase-page__content">
        <h1 id="purchase-page-title">상품 구매 페이지</h1>

        {step === 'selection' ? (
          <button
            type="button"
            className="purchase-page__button"
            onClick={() => setStep('details')}
          >
            5천원 이용권 구매
          </button>
        ) : (
          <section className="purchase-card" aria-labelledby="purchase-title">
            <h2 id="purchase-title" ref={detailsHeading} tabIndex={-1}>
              5천원 이용권
            </h2>

            <ul className="purchase-card__features">
              <li>자유 대화</li>
              <li>기능 1</li>
              <li>기능 2</li>
            </ul>

            <dl className="purchase-card__total">
              <dt>총 결제 금액</dt>
              <dd>5,000원</dd>
            </dl>

            <button
              type="button"
              className="purchase-page__button purchase-card__button"
              onClick={() => setStep('unavailable')}
            >
              구매하기
            </button>
            <p className="purchase-card__notice" role="status">
              {step === 'unavailable' ? '결제 기능은 준비 중입니다.' : ''}
            </p>
          </section>
        )}
      </div>
    </main>
  )
}

export default PurchasePage
