import { HttpInterceptorFn } from '@angular/common/http'
import { inject } from '@angular/core'
import { catchError, throwError } from 'rxjs'
import { ToastService } from '../../shared/services/toast.service'

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toastService = inject(ToastService)
  return next(req).pipe(
    catchError((error) => {
      const message = error?.error?.message ?? 'Request failed'
      toastService.error('Request failed', message)
      return throwError(() => new Error(message))
    })
  )
}
