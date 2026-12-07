import { authorizedRequest } from '../auth/authorizedRequest'

export interface Product {
  productCode: string
  productName: string
  price: number
}

interface ProductsResponse {
  productsInfo: Product[]
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null
}

function isProduct(value: unknown): value is Product {
  return (
    isRecord(value) &&
    typeof value.productCode === 'string' &&
    value.productCode.trim().length > 0 &&
    typeof value.productName === 'string' &&
    value.productName.trim().length > 0 &&
    typeof value.price === 'number' &&
    Number.isInteger(value.price) &&
    value.price > 0
  )
}

function isProductsResponse(value: unknown): value is ProductsResponse {
  return (
    isRecord(value) &&
    Array.isArray(value.productsInfo) &&
    value.productsInfo.every(isProduct)
  )
}

export async function getProducts(signal: AbortSignal): Promise<Product[]> {
  const { data } = await authorizedRequest('/v1/products', {
    method: 'GET',
    signal,
    validate: isProductsResponse,
  })
  return data.productsInfo
}
