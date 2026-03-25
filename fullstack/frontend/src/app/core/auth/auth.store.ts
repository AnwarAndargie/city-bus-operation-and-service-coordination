import { Injectable, signal } from '@angular/core'
import { LoginResponse } from '../../api/models'

@Injectable({ providedIn: 'root' })
export class AuthStore {
  readonly token = signal<string | null>(localStorage.getItem('busnexus_token'))
  readonly user = signal<LoginResponse['user'] | null>(this.readUser())

  setSession(response: LoginResponse): void {
    this.token.set(response.token)
    this.user.set(response.user)
    localStorage.setItem('busnexus_token', response.token)
    localStorage.setItem('busnexus_user', JSON.stringify(response.user))
  }

  clearSession(): void {
    this.token.set(null)
    this.user.set(null)
    localStorage.removeItem('busnexus_token')
    localStorage.removeItem('busnexus_user')
  }

  private readUser(): LoginResponse['user'] | null {
    const raw = localStorage.getItem('busnexus_user')
    return raw ? (JSON.parse(raw) as LoginResponse['user']) : null
  }
}
