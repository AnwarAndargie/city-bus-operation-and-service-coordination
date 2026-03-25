import { Injectable } from '@angular/core'
import { Observable } from 'rxjs'
import { ApiClientService } from './api-client.service'
import { DictionaryItem, IntegrationJob, PageResponse, SortingWeight, Template } from './models'

@Injectable({ providedIn: 'root' })
export class AdminApiService {
  constructor(private readonly apiClient: ApiClientService) {}

  templates(): Observable<Template[]> {
    return this.apiClient.get<Template[]>('/admin/templates')
  }

  createTemplate(payload: Omit<Template, 'id'>): Observable<Template> {
    return this.apiClient.post<Template>('/admin/templates', payload)
  }

  updateTemplate(templateId: number, payload: Omit<Template, 'id'>): Observable<Template> {
    return this.apiClient.put<Template>(`/admin/templates/${templateId}`, payload)
  }

  deleteTemplate(templateId: number): Observable<void> {
    return this.apiClient.delete<void>(`/admin/templates/${templateId}`)
  }

  sortingWeights(): Observable<SortingWeight[]> {
    return this.apiClient.get<SortingWeight[]>('/admin/sorting-weights')
  }

  updateSortingWeights(payload: {
    frequencyPriorityWeight: number
    stopPopularityWeight: number
    versionComment: string
  }): Observable<SortingWeight> {
    return this.apiClient.put<SortingWeight>('/admin/sorting-weights', payload)
  }

  dictionaries(): Observable<DictionaryItem[]> {
    return this.apiClient.get<DictionaryItem[]>('/admin/dictionaries')
  }

  createDictionary(payload: Omit<DictionaryItem, 'id'>): Observable<DictionaryItem> {
    return this.apiClient.post<DictionaryItem>('/admin/dictionaries', payload)
  }

  updateDictionary(dictionaryId: number, payload: Omit<DictionaryItem, 'id'>): Observable<DictionaryItem> {
    return this.apiClient.put<DictionaryItem>(`/admin/dictionaries/${dictionaryId}`, payload)
  }

  deleteDictionary(dictionaryId: number): Observable<void> {
    return this.apiClient.delete<void>(`/admin/dictionaries/${dictionaryId}`)
  }

  integrationJobs(page = 1, size = 20): Observable<PageResponse<IntegrationJob>> {
    return this.apiClient.get<PageResponse<IntegrationJob>>('/admin/integration/jobs', { page, size })
  }

  importIntegration(payload: { sourceType: string; payload: string }): Observable<IntegrationJob> {
    return this.apiClient.post<IntegrationJob>('/admin/integration/import', payload)
  }
}
