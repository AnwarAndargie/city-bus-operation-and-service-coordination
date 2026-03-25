export interface PaginationState {
  page: number
  size: number
}

export interface PaginationResult<T> {
  items: T[]
  total: number
  totalPages: number
  page: number
  size: number
}

export function paginateItems<T>(items: T[], page: number, size: number): PaginationResult<T> {
  const safeSize = Math.max(1, size)
  const safePage = Math.max(1, page)
  const total = items.length
  const totalPages = Math.max(1, Math.ceil(total / safeSize))
  const normalizedPage = Math.min(safePage, totalPages)
  const start = (normalizedPage - 1) * safeSize
  return {
    items: items.slice(start, start + safeSize),
    total,
    totalPages,
    page: normalizedPage,
    size: safeSize
  }
}

export function canMoveNext(page: number, totalPages: number): boolean {
  return page < totalPages
}

export function canMovePrev(page: number): boolean {
  return page > 1
}
