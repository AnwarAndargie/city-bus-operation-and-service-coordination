import { Injectable } from '@angular/core'
import { Observable } from 'rxjs'
import {
  MessageItem,
  NotificationPreference,
  PageResponse,
  ReservationCreateRequest,
  ReservationItem,
  SearchResultItem,
  SearchSuggestion
} from './models'
import { ApiClientService } from './api-client.service'

@Injectable({ providedIn: 'root' })
export class PassengerApiService {
  constructor(private readonly apiClient: ApiClientService) {}

  suggestions(q: string, limit = 10): Observable<SearchSuggestion[]> {
    return this.apiClient.get<SearchSuggestion[]>('/passenger/search/suggestions', { q, limit })
  }

  search(q: string, page = 1, size = 20): Observable<PageResponse<SearchResultItem>> {
    return this.apiClient.get<PageResponse<SearchResultItem>>('/passenger/search', { q, page, size })
  }

  getPreferences(): Observable<NotificationPreference> {
    return this.apiClient.get<NotificationPreference>('/passenger/preferences/notifications')
  }

  updatePreferences(payload: NotificationPreference): Observable<NotificationPreference> {
    return this.apiClient.put<NotificationPreference>('/passenger/preferences/notifications', payload)
  }

  createReservation(payload: ReservationCreateRequest): Observable<ReservationItem> {
    return this.apiClient.post<ReservationItem>('/passenger/reservations', payload)
  }

  reservations(page = 1, size = 20): Observable<PageResponse<ReservationItem>> {
    return this.apiClient.get<PageResponse<ReservationItem>>('/passenger/reservations', { page, size })
  }

  messages(page = 1, size = 20, status = ''): Observable<PageResponse<MessageItem>> {
    const params: Record<string, string | number> = { page, size }
    if (status) {
      params['status'] = status
    }
    return this.apiClient.get<PageResponse<MessageItem>>('/passenger/messages', params)
  }

  markRead(messageId: number): Observable<void> {
    return this.apiClient.patch<void>(`/passenger/messages/${messageId}/read`, {})
  }
}
