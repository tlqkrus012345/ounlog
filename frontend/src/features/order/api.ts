import { InvalidApiResponseError } from '../../shared/api/errors'
import { authorizedRequest } from '../auth/authorizedRequest'

export interface CreatedOrder {
  orderCode: string
  amount: number
  clientKey: string
}

function isCreatedOrder(
  value: unknown,
  testPayment: boolean,
): value is CreatedOrder {
  const clientKeyPrefix = testPayment ? 'test_gck_' : 'live_gck_'
  return (
    typeof value === 'object' &&
    value !== null &&
    'orderCode' in value &&
    typeof value.orderCode === 'string' &&
    value.orderCode.trim().length > 0 &&
    'amount' in value &&
    typeof value.amount === 'number' &&
    Number.isInteger(value.amount) &&
    value.amount > 0 &&
    'clientKey' in value &&
    typeof value.clientKey === 'string' &&
    value.clientKey.startsWith(clientKeyPrefix) &&
    value.clientKey.length > clientKeyPrefix.length
  )
}

export async function createOrder(
  productCode: string,
  testPayment: boolean,
): Promise<CreatedOrder> {
  const { data, status } = await authorizedRequest('/v1/orders', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ productCode, testPayment }),
    activity: true,
    validate: (value): value is CreatedOrder =>
      isCreatedOrder(value, testPayment),
  })

  if (status !== 201) throw new InvalidApiResponseError()
  return data
}
