import { inject } from '@angular/core'
import { CanActivateFn, Router } from '@angular/router'
import { AuthStore } from '../auth/auth.store'

export const roleGuard = (role: string): CanActivateFn => () => {
  const authStore = inject(AuthStore)
  const router = inject(Router)
  const user = authStore.user()
  if (!user?.roles?.includes(role)) {
    router.navigateByUrl('/login')
    return false
  }
  return true
}
