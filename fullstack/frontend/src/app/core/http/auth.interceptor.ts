import { HttpInterceptorFn } from '@angular/common/http'
import { inject } from '@angular/core'
import { AuthStore } from '../auth/auth.store'
import { buildAuthHeaders, generateTraceId } from './request-header.util'

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authStore = inject(AuthStore)
  const token = authStore.token()
  const headers = buildAuthHeaders(token, generateTraceId())
  return next(req.clone({ setHeaders: headers }))
}
