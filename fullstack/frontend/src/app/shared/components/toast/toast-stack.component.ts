import { CommonModule } from '@angular/common'
import { Component } from '@angular/core'
import { ToastService } from '../../services/toast.service'

@Component({
  selector: 'bus-toast-stack',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './toast-stack.component.html'
})
export class ToastStackComponent {
  constructor(readonly toastService: ToastService) {}

  classFor(type: string): string {
    if (type === 'success') {
      return 'border-emerald-300 bg-emerald-50 text-emerald-900'
    }
    if (type === 'warning') {
      return 'border-amber-300 bg-amber-50 text-amber-900'
    }
    return 'border-rose-300 bg-rose-50 text-rose-900'
  }
}
