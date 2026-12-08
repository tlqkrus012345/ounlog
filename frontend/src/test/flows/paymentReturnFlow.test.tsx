import { render, screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { StrictMode } from 'react'
import { MemoryRouter } from 'react-router-dom'
import { describe, expect, it, vi } from 'vitest'
import { AuthProvider } from '../../features/auth/AuthProvider'
import { AppRoutes } from '../../routes/AppRoutes'
import { tokenResponse } from '../authFixture'
import { server } from '../server'

const successPath =
  '/purchase/success?paymentKey=test-payment-key&orderId=ORD_TEST_1&amount=5000'

function renderReturn(path: string) {
  render(
    <StrictMode>
      <MemoryRouter initialEntries={[path]}>
        <AuthProvider>
          <AppRoutes />
        </AuthProvider>
      </MemoryRouter>
    </StrictMode>,
  )
}

describe('토스 결제 인증 결과 복귀', () => {
  it('로그인이 복구될 때까지 기다린 뒤 인증 결과를 한 번 전달한다', async () => {
    let resolveLogin!: () => void
    const loginReady = new Promise<void>((resolve) => {
      resolveLogin = resolve
    })
    const confirm = vi.fn(async ({ request }: { request: Request }) => {
      expect(request.headers.get('Authorization')).toBe('Bearer access-token')
      expect(await request.json()).toEqual({
        paymentKey: 'test-payment-key',
        orderId: 'ORD_TEST_1',
        amount: 5000,
      })
      return HttpResponse.json(
        {
          status: 501,
          code: 'PAYMENT_CONFIRMATION_NOT_IMPLEMENTED',
          message: '결제 승인 기능은 준비 중입니다.',
          path: '/v1/payments/confirm',
        },
        { status: 501 },
      )
    })
    server.use(
      http.post('/v1/auth/refresh', async () => {
        await loginReady
        return HttpResponse.json(tokenResponse())
      }),
      http.post('/v1/payments/confirm', confirm),
    )
    renderReturn(successPath)

    try {
      expect(
        await screen.findByText('로그인 상태를 확인하고 있습니다.'),
      ).toBeVisible()
      expect(confirm).not.toHaveBeenCalled()
    } finally {
      resolveLogin()
    }

    expect(
      await screen.findByText(
        '결제 인증 결과를 전달했습니다. 결제 승인 기능은 준비 중입니다.',
      ),
    ).toBeVisible()
    expect(confirm).toHaveBeenCalledTimes(1)
  })

  it.each([
    '/purchase/success?paymentKey=test-payment-key&orderId=ORD_TEST_1',
    `${successPath}&amount=6300`,
  ])('필수값이 없거나 중복된 주소에서는 요청하지 않는다 (%s)', async (path) => {
    const confirm = vi.fn(() => new HttpResponse(null, { status: 204 }))
    server.use(
      http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
      http.post('/v1/payments/confirm', confirm),
    )
    renderReturn(path)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '이 주문의 결제를 확인할 수 없습니다.',
    )
    expect(confirm).not.toHaveBeenCalled()
  })

  it('실패 경로에서는 로그인한 상태여도 승인 요청을 보내지 않는다', async () => {
    const confirm = vi.fn(() => new HttpResponse(null, { status: 204 }))
    server.use(
      http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
      http.post('/v1/payments/confirm', confirm),
    )
    renderReturn(successPath.replace('/success', '/fail'))

    expect(await screen.findByText('결제가 중단되었습니다.')).toBeVisible()
    expect(
      await screen.findByRole('button', { name: '로그아웃' }),
    ).toBeVisible()
    expect(confirm).not.toHaveBeenCalled()
  })

  it('로그인 상태가 없으면 인증 결과를 보내기 전에 로그인 안내를 표시한다', async () => {
    const confirm = vi.fn(() => new HttpResponse(null, { status: 204 }))
    server.use(http.post('/v1/payments/confirm', confirm))
    renderReturn(successPath)

    expect(
      await screen.findByText('결제를 확인하려면 다시 로그인해 주세요.'),
    ).toBeVisible()
    expect(confirm).not.toHaveBeenCalled()
  })
})
