import { Link } from 'react-router-dom'
import './PurchasePage.css'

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
        {failed && <Link to="/purchase">구매 화면으로 돌아가기</Link>}
      </div>
    </main>
  )
}
