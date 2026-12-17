import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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
const approved = {
  orderId: 'ORD_TEST_1',
  amount: 5000,
  status: 'PAID',
  approvedAt: '2026-12-08T01:00:00Z',
  paymentMode: 'TEST',
}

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
      return HttpResponse.json(approved)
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
      await screen.findByRole('heading', {
        name: '테스트 결제가 완료되었습니다.',
      }),
    ).toBeVisible()
    expect(screen.getByText('5,000원')).toBeVisible()
    expect(confirm).toHaveBeenCalledTimes(1)
  })

  it('운영 결제가 완료되면 운영 결제 완료 문구를 표시한다', async () => {
    server.use(
      http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
      http.post('/v1/payments/confirm', () =>
        HttpResponse.json({ ...approved, paymentMode: 'LIVE' }),
      ),
    )
    renderReturn(successPath)

    expect(
      await screen.findByRole('heading', { name: '결제가 완료되었습니다.' }),
    ).toBeVisible()
  })

  it('승인 결과가 미확정이면 같은 결제 결과를 다시 확인할 수 있다', async () => {
    const confirm = vi
      .fn<() => Response>(() => HttpResponse.json(approved))
      .mockReturnValueOnce(
        HttpResponse.json(
          { ...approved, status: 'PENDING', approvedAt: null },
          { status: 202 },
        ),
      )
    server.use(
      http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
      http.post('/v1/payments/confirm', confirm),
    )
    const user = userEvent.setup()
    renderReturn(successPath)

    expect(screen.queryByText('테스트 결제가 완료되었습니다.')).toBeNull()
    await user.click(
      await screen.findByRole('button', { name: '결제 상태 다시 확인' }),
    )

    expect(
      await screen.findByRole('heading', {
        name: '테스트 결제가 완료되었습니다.',
      }),
    ).toBeVisible()
    expect(confirm).toHaveBeenCalledTimes(2)
  })

  it('승인이 거절되면 결제 실패와 구매 화면 링크를 표시한다', async () => {
    server.use(
      http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
      http.post('/v1/payments/confirm', () =>
        HttpResponse.json({ ...approved, status: 'FAILED', approvedAt: null }),
      ),
    )
    renderReturn(successPath)

    expect(await screen.findByRole('alert')).toHaveTextContent(
      '결제에 실패했습니다.',
    )
    expect(
      screen.getByRole('link', { name: '구매 화면으로 돌아가기' }),
    ).toHaveAttribute('href', '/purchase')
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

  it.each([
    ['/purchase/fail?code=PAY_PROCESS_CANCELED', '결제 진행을 취소했습니다.'],
    [
      '/purchase/fail?code=REJECT_CARD_COMPANY',
      '카드 인증에 실패했습니다. 다시 시도해 주세요.',
    ],
    [
      '/purchase/fail?code=PAY_PROCESS_ABORTED',
      '결제 중 오류가 발생했습니다. 다시 시도해 주세요.',
    ],
    [successPath.replace('/success', '/fail'), '결제가 중단되었습니다.'],
  ])(
    '실패 복귀에서 문구를 구분하고 승인 요청을 보내지 않는다 (%s)',
    async (path, title) => {
      const confirm = vi.fn(() => new HttpResponse(null, { status: 204 }))
      server.use(
        http.post('/v1/auth/refresh', () => HttpResponse.json(tokenResponse())),
        http.post('/v1/payments/confirm', confirm),
      )
      renderReturn(path)

      expect(await screen.findByRole('heading', { name: title })).toBeVisible()
      expect(
        await screen.findByRole('button', { name: '로그아웃' }),
      ).toBeVisible()
      expect(confirm).not.toHaveBeenCalled()
    },
  )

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
