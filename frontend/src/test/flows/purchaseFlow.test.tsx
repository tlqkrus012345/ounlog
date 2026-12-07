import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../../features/auth/AuthProvider'
import { AppRoutes } from '../../routes/AppRoutes'
import { authError, tokenResponse } from '../authFixture'
import { server } from '../server'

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
          { productCode: 'PASS_DAY', productName: '하루 이용권', price: 6300 },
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

    await user.click(screen.getByRole('button', { name: '구매하기' }))
    expect(screen.getByText('결제 기능은 준비 중입니다.')).toBeVisible()

    await user.click(
      screen.getByRole('button', { name: '상품 목록으로 돌아가기' }),
    )
    expect(selectWeeklyPass()).toBeVisible()
    expect(
      screen.getByRole('heading', { name: '상품 구매 페이지' }),
    ).toHaveFocus()

    await user.click(selectWeeklyPass())
    expect(screen.queryByText('결제 기능은 준비 중입니다.')).toBeNull()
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
