import { InvalidApiResponseError } from '../../shared/api/errors'
import { authorizedRequest } from '../auth/authorizedRequest'

export interface CreatedOrder {
  orderCode: string
  amount: number
}

function isCreatedOrder(value: unknown): value is CreatedOrder {
  return (
    typeof value === 'object' &&
    value !== null &&
    'orderCode' in value &&
    typeof value.orderCode === 'string' &&
    value.orderCode.trim().length > 0 &&
    'amount' in value &&
    typeof value.amount === 'number' &&
    Number.isInteger(value.amount) &&
    value.amount > 0
  )
}

export async function createOrder(productCode: string): Promise<CreatedOrder> {
  const { data, status } = await authorizedRequest('/v1/orders', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ productCode }),
    activity: true,
    validate: isCreatedOrder,
  })

  if (status !== 201) throw new InvalidApiResponseError()
  return data
}
