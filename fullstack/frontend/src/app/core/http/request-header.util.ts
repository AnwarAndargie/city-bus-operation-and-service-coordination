export function buildAuthHeaders(token: string | null, traceId: string): Record<string, string> {
  return token
    ? {
        Authorization: `Bearer ${token}`,
        'X-Trace-Id': traceId
      }
    : {
        'X-Trace-Id': traceId
      }
}

export function generateTraceId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`
}
