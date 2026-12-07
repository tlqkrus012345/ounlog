import { useEffect, useRef, useState } from 'react'
import { getProducts, type Product } from '../../features/product/api'
import './PurchasePage.css'

type ProductList =
  { status: 'loading' | 'error' } | { status: 'ready'; products: Product[] }

const priceFormat = new Intl.NumberFormat('ko-KR')

function PurchasePage() {
  const [list, setList] = useState<ProductList>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const [selected, setSelected] = useState<Product | null>(null)
  const [purchaseUnavailable, setPurchaseUnavailable] = useState(false)
  const pageHeading = useRef<HTMLHeadingElement>(null)
  const detailsHeading = useRef<HTMLHeadingElement>(null)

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
              <dd>{priceFormat.format(selected.price)}원</dd>
            </dl>

            <button
              type="button"
              className="purchase-page__button purchase-card__button"
              onClick={() => setPurchaseUnavailable(true)}
            >
              구매하기
            </button>
            <p className="purchase-card__notice" role="status">
              {purchaseUnavailable ? '결제 기능은 준비 중입니다.' : ''}
            </p>
          </section>
        )}
      </div>
      {selected && (
        <button
          type="button"
          className="purchase-page__backdrop"
          aria-label="상품 목록으로 돌아가기"
          onClick={() => {
            setSelected(null)
            setPurchaseUnavailable(false)
            pageHeading.current?.focus()
          }}
        />
      )}
    </main>
  )
}

export default PurchasePage
