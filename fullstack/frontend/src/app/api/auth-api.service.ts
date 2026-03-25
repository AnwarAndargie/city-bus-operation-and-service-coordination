import { Injectable } from '@angular/core'
import { Observable } from 'rxjs'
import { ApiClientService } from './api-client.service'
import { LoginRequest, LoginResponse } from './models'

@Injectable({ providedIn: 'root' })
export class AuthApiService {
  constructor(private readonly apiClient: ApiClientService) {}

  login(payload: LoginRequest): Observable<LoginResponse> {
    return this.apiClient.post<LoginResponse>('/auth/login', payload)
  }

  logout(): Observable<void> {
    return this.apiClient.post<void>('/auth/logout', {})
  }

  me(): Observable<LoginResponse['user']> {
    return this.apiClient.get<LoginResponse['user']>('/auth/me')
  }
}
