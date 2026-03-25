import { CommonModule } from '@angular/common'
import { Component, signal } from '@angular/core'
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router'
import { filter } from 'rxjs'
import { AuthApiService } from '../../api/auth-api.service'
import { AuthStore } from '../auth/auth.store'
import { ToastService } from '../../shared/services/toast.service'
import { LucideIconComponent } from '../../shared/components/icon/lucide-icon.component'
import { navForRole, pageTitleForUrl } from './navigation.util'

@Component({
  selector: 'bus-app-shell',
  standalone: true,
  imports: [CommonModule, RouterLink, RouterLinkActive, RouterOutlet, LucideIconComponent],
  templateUrl: './app-shell.component.html'
})
export class AppShellComponent {
  readonly sidebarOpen = signal(false)
  readonly userMenuOpen = signal(false)
  readonly pageTitle = signal('Dashboard')

  constructor(
    readonly authStore: AuthStore,
    private readonly authApi: AuthApiService,
    private readonly router: Router,
    private readonly toastService: ToastService
  ) {
    this.pageTitle.set(pageTitleForUrl(this.router.url))
    this.router.events.pipe(filter((event) => event instanceof NavigationEnd)).subscribe(() => {
      this.pageTitle.set(pageTitleForUrl(this.router.url))
      this.sidebarOpen.set(false)
      this.userMenuOpen.set(false)
    })
  }

  logout(): void {
    this.authApi.logout().subscribe({
      next: () => this.finishLogout(),
      error: () => this.finishLogout()
    })
  }

  private finishLogout(): void {
    this.authStore.clearSession()
    this.toastService.success('Logged out', 'Session closed successfully')
    this.router.navigateByUrl('/login')
  }

  role(): string {
    return this.authStore.user()?.roles?.[0] ?? 'UNKNOWN'
  }

  navItems() {
    return navForRole(this.role())
  }
}
