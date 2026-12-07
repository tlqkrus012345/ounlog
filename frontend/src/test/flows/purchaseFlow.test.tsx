import { act, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../../features/auth/AuthProvider'
import { AppRoutes } from '../../routes/AppRoutes'
import { authError, tokenResponse } from '../authFixture'
import { server } from '../server'

const paymentSdk = vi.hoisted(() => {
  const events = new Map<string, () => Promise<void>>()
  const paymentWindow = {
    on: (name: string, listener: () => Promise<void>) =>
      events.set(name, listener),
    destroy: vi.fn(async () => undefined),
  }
  const setAmount = vi.fn(async () => undefined)
  const renderPaymentWindow = vi.fn(async () => paymentWindow)
  const requestPayment = vi.fn(async () => undefined)
  const widgets = vi.fn(() => ({
    setAmount,
    renderPaymentWindow,
    requestPayment,
  }))
  const load = vi.fn(async () => ({ widgets }))
  return {
    events,
    setAmount,
    renderPaymentWindow,
    requestPayment,
    widgets,
    load,
  }
})

vi.mock('@tosspayments/tosspayments-sdk', () => ({
  ANONYMOUS: 'ANONYMOUS',
  loadTossPayments: paymentSdk.load,
}))

beforeEach(() => {
  vi.clearAllMocks()
  vi.stubEnv('VITE_TOSS_PAYMENTS_CLIENT_KEY', 'test_gck_fixture')
  paymentSdk.events.clear()
})

afterEach(() => vi.unstubAllEnvs())

function renderPurchase() {
  render(
    <MemoryRouter initialEntries={['/purchase']}>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </MemoryRouter>,
  )
}

function restoreMember() {
  server.use(
    http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
  )
}

const dayPass = {
  productCode: 'PASS_DAY',
  productName: '하루 이용권',
  price: 6300,
}

function listDayPass() {
  server.use(
    http.get('/v1/products', () =>
      HttpResponse.json({ productsInfo: [dayPass] }),
    ),
  )
}

describe('구매 화면 상품 조회', () => {
  it('인증 후 자동 조회하고 응답에서 선택한 상품을 상세 카드에 표시한다', async () => {
    restoreMember()
    let resolveResponse!: () => void
    const responseReady = new Promise<void>((resolve) => {
      resolveResponse = resolve
    })
    const getProducts = vi.fn(async ({ request }: { request: Request }) => {
      expect(request.headers.get('Authorization')).toBe('Bearer access-token')
      await responseReady
      return HttpResponse.json({
        productsInfo: [
          dayPass,
          { productCode: 'PASS_WEEK', productName: '주간 이용권', price: 9500 },
        ],
      })
    })
    server.use(http.get('/v1/products', getProducts))
    const user = userEvent.setup()

    renderPurchase()

    try {
      expect(await screen.findByText('상품을 불러오고 있습니다.')).toBeVisible()
    } finally {
      resolveResponse()
    }
    expect(
      await screen.findByRole('button', { name: '하루 이용권 구매' }),
    ).toBeVisible()
    const selectWeeklyPass = () =>
      screen.getByRole('button', { name: '주간 이용권 구매' })
    await user.click(selectWeeklyPass())

    expect(screen.getByRole('heading', { name: '주간 이용권' })).toBeVisible()
    expect(screen.getByText('9,500원')).toBeVisible()

    await user.click(
      screen.getByRole('button', { name: '상품 목록으로 돌아가기' }),
    )
    expect(selectWeeklyPass()).toBeVisible()
    expect(
      screen.getByRole('heading', { name: '상품 구매 페이지' }),
    ).toHaveFocus()

    await user.click(selectWeeklyPass())
    expect(screen.getByRole('button', { name: '구매하기' })).toBeEnabled()
    expect(getProducts).toHaveBeenCalledTimes(1)
  })

  it('비회원은 상품 조회 전에 로그인 화면으로 이동한다', async () => {
    const getProducts = vi.fn(() => HttpResponse.json({ productsInfo: [] }))
    server.use(http.get('/v1/products', getProducts))

    renderPurchase()

    expect(await screen.findByRole('heading', { name: '로그인' })).toBeVisible()
    expect(getProducts).not.toHaveBeenCalled()
  })

  it('상품을 조회할 때 세션이 만료됐으면 만료 안내와 로그인 화면을 표시한다', async () => {
    restoreMember()
    server.use(http.get('/v1/products', () => authError('SESSION_EXPIRED')))

    renderPurchase()

    expect(await screen.findByRole('heading', { name: '로그인' })).toBeVisible()
    expect(
      screen.getByText('로그인이 만료되었습니다. 다시 로그인해 주세요.'),
    ).toBeVisible()
  })

  it('조회 실패 후 다시 시도하고 빈 목록을 안내한다', async () => {
    restoreMember()
    const getProducts = vi
      .fn<() => Response>(() => HttpResponse.json({ productsInfo: [] }))
      .mockReturnValueOnce(authError('INTERNAL_SERVER_ERROR', 500))
    server.use(http.get('/v1/products', getProducts))
    const user = userEvent.setup()

    renderPurchase()

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '상품을 불러오지 못했습니다.',
    )
    await user.click(screen.getByRole('button', { name: '다시 시도' }))
    expect(await screen.findByText('등록된 상품이 없습니다.')).toBeVisible()
    expect(getProducts).toHaveBeenCalledTimes(2)
  })
})

describe('구매 화면 주문과 결제창', () => {
  it('생성한 주문의 확정 금액으로 창을 열고 SDK 요청에 같은 주문 번호를 전달한다', async () => {
    restoreMember()
    listDayPass()
    let resolveResponse!: () => void
    const responseReady = new Promise<void>((resolve) => {
      resolveResponse = resolve
    })
    const postOrder = vi.fn(async ({ request }: { request: Request }) => {
      expect(request.headers.get('Authorization')).toBe('Bearer access-token')
      expect(await request.json()).toEqual({ productCode: 'PASS_DAY' })
      await responseReady
      return HttpResponse.json(
        { orderCode: 'ORD_DAY', amount: 5900 },
        { status: 201 },
      )
    })
    server.use(http.post('/v1/orders', postOrder))
    const user = userEvent.setup()

    renderPurchase()
    await user.click(
      await screen.findByRole('button', { name: '하루 이용권 구매' }),
    )
    const purchase = screen.getByRole('button', { name: '구매하기' })

    try {
      await user.dblClick(purchase)
      expect(purchase).toBeDisabled()
      expect(purchase).toHaveTextContent('주문 생성 중')
      expect(
        screen.getByRole('button', { name: '상품 목록으로 돌아가기' }),
      ).toBeDisabled()
    } finally {
      resolveResponse()
    }

    expect(await screen.findByText('주문번호 ORD_DAY')).toBeVisible()
    expect(screen.getByText('5,900원')).toBeVisible()
    expect(purchase).toBeDisabled()
    expect(postOrder).toHaveBeenCalledTimes(1)
    expect(paymentSdk.load).toHaveBeenCalledWith('test_gck_fixture')
    expect(paymentSdk.setAmount).toHaveBeenCalledWith({
      currency: 'KRW',
      value: 5900,
    })
    expect(paymentSdk.renderPaymentWindow).toHaveBeenCalledWith({
      orderName: '하루 이용권',
    })
    expect(paymentSdk.requestPayment).not.toHaveBeenCalled()

    const request = paymentSdk.events.get('paymentRequest')!
    await request()
    await request()

    expect(paymentSdk.requestPayment).toHaveBeenCalledTimes(1)
    expect(paymentSdk.requestPayment).toHaveBeenCalledWith({
      orderId: 'ORD_DAY',
      orderName: '하루 이용권',
      successUrl: new URL('/purchase/success', window.location.origin).href,
      failUrl: new URL('/purchase/fail', window.location.origin).href,
    })
  })

  it('주문 생성에 실패하면 상세 화면에서 구매를 다시 시도할 수 있다', async () => {
    restoreMember()
    listDayPass()
    const postOrder = vi
      .fn<() => Response>(() =>
        HttpResponse.json(
          { orderCode: 'ORD_RETRY', amount: 6300 },
          { status: 201 },
        ),
      )
      .mockReturnValueOnce(
        HttpResponse.json(
          {
            status: 404,
            code: 'PRODUCT_NOT_FOUND',
            message: '등록된 상품이 아닙니다.',
            path: '/v1/orders',
          },
          { status: 404 },
        ),
      )
    server.use(http.post('/v1/orders', postOrder))
    const user = userEvent.setup()

    renderPurchase()
    await user.click(
      await screen.findByRole('button', { name: '하루 이용권 구매' }),
    )
    const purchase = screen.getByRole('button', { name: '구매하기' })
    await user.click(purchase)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '주문을 만들지 못했습니다. 다시 시도해 주세요.',
    )
    expect(paymentSdk.load).not.toHaveBeenCalled()
    expect(purchase).toBeEnabled()
    await user.click(purchase)

    expect(await screen.findByText('주문번호 ORD_RETRY')).toBeVisible()
    expect(screen.queryByRole('alert')).toBeNull()
    expect(postOrder).toHaveBeenCalledTimes(2)
  })

  it('결제창 렌더링에 실패하거나 닫아도 같은 주문으로 다시 열 수 있다', async () => {
    restoreMember()
    listDayPass()
    const postOrder = vi.fn(() =>
      HttpResponse.json(
        { orderCode: 'ORD_KEEP', amount: 6300 },
        { status: 201 },
      ),
    )
    server.use(http.post('/v1/orders', postOrder))
    paymentSdk.renderPaymentWindow.mockRejectedValueOnce(
      new Error('SDK failed'),
    )
    const user = userEvent.setup()

    renderPurchase()
    await user.click(
      await screen.findByRole('button', { name: '하루 이용권 구매' }),
    )
    await user.click(screen.getByRole('button', { name: '구매하기' }))
    expect(await screen.findByRole('alert')).toHaveTextContent(
      '결제창을 열지 못했습니다.',
    )

    await user.click(screen.getByRole('button', { name: '결제창 다시 열기' }))
    await act(async () => paymentSdk.events.get('cancel')!())
    expect(
      await screen.findByText('결제 진행을 취소했습니다. 주문번호 ORD_KEEP'),
    ).toBeVisible()
    await user.click(screen.getByRole('button', { name: '결제창 다시 열기' }))

    expect(paymentSdk.renderPaymentWindow).toHaveBeenCalledTimes(3)
    expect(postOrder).toHaveBeenCalledTimes(1)
  })

  it('테스트 클라이언트 키가 설정되지 않으면 주문 요청 전에 안내한다', async () => {
    restoreMember()
    listDayPass()
    vi.stubEnv('VITE_TOSS_PAYMENTS_CLIENT_KEY', '')
    const postOrder = vi.fn(() => new HttpResponse(null, { status: 500 }))
    server.use(http.post('/v1/orders', postOrder))
    const user = userEvent.setup()

    renderPurchase()
    await user.click(
      await screen.findByRole('button', { name: '하루 이용권 구매' }),
    )
    await user.click(screen.getByRole('button', { name: '구매하기' }))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '결제 설정을 확인해 주세요.',
    )
    expect(postOrder).not.toHaveBeenCalled()
    expect(paymentSdk.load).not.toHaveBeenCalled()
  })
})
