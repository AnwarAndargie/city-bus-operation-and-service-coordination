import { ApiResponse } from './models'

export function unwrapApiResponse<T>(response: ApiResponse<T>): T {
  if (!response.success) {
    throw new Error(response.message)
  }
  return response.data
}

export function resolveErrorMessage(error: unknown): string {
  const value = error as { error?: { message?: string }; message?: string }
  return value?.error?.message ?? value?.message ?? 'Unexpected error'
}
