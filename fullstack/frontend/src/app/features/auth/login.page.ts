import { CommonModule } from '@angular/common'
import { Component, OnInit, signal } from '@angular/core'
import { FormsModule } from '@angular/forms'
import { Router } from '@angular/router'
import { AuthApiService } from '../../api/auth-api.service'
import { AuthStore } from '../../core/auth/auth.store'
import { ToastService } from '../../shared/services/toast.service'

@Component({
  selector: 'bus-login-page',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './login.page.html'
})
export class LoginPage implements OnInit {
  username = ''
  password = ''
  loading = signal(false)
  error = signal('')

  constructor(
    private readonly authApi: AuthApiService,
    private readonly authStore: AuthStore,
    private readonly router: Router,
    private readonly toastService: ToastService
  ) {}

  ngOnInit(): void {
    const user = this.authStore.user()
    if (user) {
      const role = user.roles[0]
      if (role === 'PASSENGER') {
        this.router.navigateByUrl('/passenger/dashboard')
      } else if (role === 'DISPATCHER') {
        this.router.navigateByUrl('/dispatcher/dashboard')
      } else {
        this.router.navigateByUrl('/admin/dashboard')
      }
    }
  }

  submit(): void {
    this.error.set('')
    this.loading.set(true)
    this.authApi.login({ username: this.username, password: this.password }).subscribe({
      next: (response) => {
        this.authStore.setSession(response)
        const role = response.user.roles[0]
        this.toastService.success('Welcome back', `Signed in as ${response.user.username}`)
        if (role === 'PASSENGER') {
          this.router.navigateByUrl('/passenger/dashboard')
        } else if (role === 'DISPATCHER') {
          this.router.navigateByUrl('/dispatcher/dashboard')
        } else {
          this.router.navigateByUrl('/admin/dashboard')
        }
        this.loading.set(false)
      },
      error: (err: Error) => {
        this.error.set(err.message)
        this.loading.set(false)
      }
    })
  }
}
