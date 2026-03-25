import { Injectable, signal } from '@angular/core'

export type ToastType = 'success' | 'error' | 'warning'

export interface ToastMessage {
  id: string
  type: ToastType
  title: string
  detail?: string
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  readonly toasts = signal<ToastMessage[]>([])

  success(title: string, detail?: string): void {
    this.push({ type: 'success', title, detail })
  }

  error(title: string, detail?: string): void {
    this.push({ type: 'error', title, detail })
  }

  warning(title: string, detail?: string): void {
    this.push({ type: 'warning', title, detail })
  }

  dismiss(id: string): void {
    this.toasts.update((items) => items.filter((item) => item.id !== id))
  }

  private push(payload: Omit<ToastMessage, 'id'>): void {
    const id = `${Date.now()}-${Math.random().toString(16).slice(2)}`
    this.toasts.update((items) => [{ ...payload, id }, ...items].slice(0, 5))
    setTimeout(() => this.dismiss(id), 5000)
  }
}
