import { HttpClient, HttpErrorResponse } from '@angular/common/http'
import { Injectable } from '@angular/core'
import { Observable, catchError, map, throwError } from 'rxjs'
import { ApiResponse } from './models'
import { resolveErrorMessage, unwrapApiResponse } from './api-response.util'

@Injectable({ providedIn: 'root' })
export class ApiClientService {
  private readonly baseUrl = this.resolveBaseUrl()

  constructor(private readonly http: HttpClient) {}

  get<T>(path: string, params?: Record<string, string | number | boolean>): Observable<T> {
    return this.http.get<ApiResponse<T>>(`${this.baseUrl}${path}`, { params: params as never }).pipe(
      map((res) => unwrapApiResponse(res)),
      catchError((err) => this.handle(err))
    )
  }

  post<T>(path: string, body?: unknown): Observable<T> {
    return this.http.post<ApiResponse<T>>(`${this.baseUrl}${path}`, body ?? {}).pipe(
      map((res) => unwrapApiResponse(res)),
      catchError((err) => this.handle(err))
    )
  }

  put<T>(path: string, body: unknown): Observable<T> {
    return this.http.put<ApiResponse<T>>(`${this.baseUrl}${path}`, body).pipe(
      map((res) => unwrapApiResponse(res)),
      catchError((err) => this.handle(err))
    )
  }

  patch<T>(path: string, body?: unknown): Observable<T> {
    return this.http.patch<ApiResponse<T>>(`${this.baseUrl}${path}`, body ?? {}).pipe(
      map((res) => unwrapApiResponse(res)),
      catchError((err) => this.handle(err))
    )
  }

  delete<T>(path: string): Observable<T> {
    return this.http.delete<ApiResponse<T>>(`${this.baseUrl}${path}`).pipe(
      map((res) => unwrapApiResponse(res)),
      catchError((err) => this.handle(err))
    )
  }

  private handle(err: HttpErrorResponse): Observable<never> {
    const message = resolveErrorMessage(err)
    return throwError(() => new Error(message))
  }

  private resolveBaseUrl(): string {
    const browserGlobal = globalThis as { __BUSNEXUS_API_BASE__?: string; location?: Location }
    if (browserGlobal.__BUSNEXUS_API_BASE__) {
      return browserGlobal.__BUSNEXUS_API_BASE__.replace(/\/$/, '')
    }

    const location = browserGlobal.location
    if (!location) {
      return 'http://localhost:8080/api/v1'
    }
    return `${location.protocol}//${location.hostname}:8080/api/v1`
  }
}
