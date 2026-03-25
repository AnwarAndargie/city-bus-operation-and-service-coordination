import { Injectable } from '@angular/core'
import { Observable } from 'rxjs'
import { ApiClientService } from './api-client.service'
import { PageResponse, TaskDetail, TaskItem } from './models'

@Injectable({ providedIn: 'root' })
export class DispatcherApiService {
  constructor(private readonly apiClient: ApiClientService) {}

  tasks(page = 1, size = 20, category = '', status = ''): Observable<PageResponse<TaskItem>> {
    const params: Record<string, string | number> = { page, size }
    if (category) {
      params['category'] = category
    }
    if (status) {
      params['status'] = status
    }
    return this.apiClient.get<PageResponse<TaskItem>>('/dispatcher/tasks', params)
  }

  approve(taskId: number, comment: string): Observable<void> {
    return this.apiClient.post<void>(`/dispatcher/tasks/${taskId}/approve`, { comment })
  }

  reject(taskId: number, comment: string): Observable<void> {
    return this.apiClient.post<void>(`/dispatcher/tasks/${taskId}/reject`, { comment })
  }

  returnTask(taskId: number, comment: string): Observable<void> {
    return this.apiClient.post<void>(`/dispatcher/tasks/${taskId}/return`, { comment })
  }

  batchAction(taskIds: number[], action: 'APPROVE' | 'REJECT', comment: string): Observable<void> {
    return this.apiClient.post<void>('/dispatcher/tasks/batch', { taskIds, action, comment })
  }

  taskDetail(taskId: number): Observable<TaskDetail> {
    return this.apiClient.get<TaskDetail>(`/dispatcher/tasks/${taskId}`)
  }
}
