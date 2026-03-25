import { CommonModule } from '@angular/common'
import { Component, OnInit, signal } from '@angular/core'
import { FormsModule } from '@angular/forms'
import { ActivatedRoute, Router } from '@angular/router'
import { DispatcherApiService } from '../../api/dispatcher-api.service'
import { PageResponse, TaskDetail, TaskItem } from '../../api/models'
import { ModalComponent } from '../../shared/components/modal/modal.component'
import { SkeletonBlockComponent } from '../../shared/components/skeleton/skeleton-block.component'
import { SummaryCardComponent } from '../../shared/components/summary-card/summary-card.component'
import { LucideIconComponent } from '../../shared/components/icon/lucide-icon.component'
import { ToastService } from '../../shared/services/toast.service'
import { canMoveNext, canMovePrev } from '../../shared/utils/pagination.util'
import { statusBadgeClass } from '../../shared/utils/status-badge.util'

type DispatcherSection = 'dashboard' | 'tasks' | 'workflow'

@Component({
  selector: 'bus-dispatcher-page',
  standalone: true,
  imports: [CommonModule, FormsModule, SummaryCardComponent, ModalComponent, SkeletonBlockComponent, LucideIconComponent],
  templateUrl: './dispatcher.page.html'
})
export class DispatcherPage implements OnInit {
  readonly section = signal<DispatcherSection>('dashboard')
  readonly loading = signal(false)
  readonly error = signal('')
  readonly tasks = signal<PageResponse<TaskItem> | null>(null)
  readonly selectedIds = signal<number[]>([])
  readonly tasksPage = signal(1)
  readonly tasksSize = 10

  readonly detailModalOpen = signal(false)
  readonly detailLoading = signal(false)
  readonly selectedTaskDetail = signal<TaskDetail | null>(null)
  readonly openActionMenu = signal<string | null>(null)

  actionComment = 'Reviewed by dispatcher'

  constructor(
    private readonly dispatcherApi: DispatcherApiService,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.url.subscribe((segments) => {
      const key = segments[segments.length - 1]?.path
      if (key === 'tasks') {
        this.section.set('tasks')
      } else if (key === 'workflow') {
        this.section.set('workflow')
      } else {
        this.section.set('dashboard')
      }
    })
    this.loadTasks()
  }

  navigate(section: DispatcherSection): void {
    this.section.set(section)
    this.router.navigateByUrl(`/dispatcher/${section}`)
  }

  loadTasks(): void {
    this.loading.set(true)
    this.error.set('')
    this.dispatcherApi.tasks(this.tasksPage(), this.tasksSize).subscribe({
      next: (data) => {
        this.tasks.set(data)
        this.loading.set(false)
      },
      error: (err: Error) => {
        this.error.set(err.message)
        this.loading.set(false)
      }
    })
  }

  toggleSelection(taskId: number, checked: boolean): void {
    if (checked) {
      this.selectedIds.update((ids) => Array.from(new Set([...ids, taskId])))
      return
    }
    this.selectedIds.update((ids) => ids.filter((id) => id !== taskId))
  }

  changeTasksPage(direction: 'next' | 'prev'): void {
    const page = this.tasks()?.page ?? 1
    const totalPages = this.tasks()?.totalPages ?? 1
    if (direction === 'next' && canMoveNext(page, totalPages)) {
      this.tasksPage.set(page + 1)
      this.loadTasks()
    }
    if (direction === 'prev' && canMovePrev(page)) {
      this.tasksPage.set(page - 1)
      this.loadTasks()
    }
  }

  toggleActionMenu(menuId: string): void {
    this.openActionMenu.set(this.openActionMenu() === menuId ? null : menuId)
  }

  closeActionMenu(): void {
    this.openActionMenu.set(null)
  }

  openTaskDetail(taskId: number): void {
    this.detailModalOpen.set(true)
    this.detailLoading.set(true)
    this.selectedTaskDetail.set(null)
    this.dispatcherApi.taskDetail(taskId).subscribe({
      next: (data) => {
        this.selectedTaskDetail.set(data)
        this.detailLoading.set(false)
      },
      error: () => this.detailLoading.set(false)
    })
  }

  approve(taskId: number): void {
    this.dispatcherApi.approve(taskId, this.actionComment).subscribe({
      next: () => {
        this.toastService.success('Task approved', `Task #${taskId}`)
        this.closeActionMenu()
        this.loadTasks()
      }
    })
  }

  reject(taskId: number): void {
    this.dispatcherApi.reject(taskId, this.actionComment).subscribe({
      next: () => {
        this.toastService.warning('Task rejected', `Task #${taskId}`)
        this.closeActionMenu()
        this.loadTasks()
      }
    })
  }

  returnTask(taskId: number): void {
    this.dispatcherApi.returnTask(taskId, this.actionComment).subscribe({
      next: () => {
        this.toastService.warning('Task returned', `Task #${taskId}`)
        this.closeActionMenu()
        this.loadTasks()
      }
    })
  }

  batch(action: 'APPROVE' | 'REJECT'): void {
    const ids = this.selectedIds()
    if (ids.length === 0) {
      this.toastService.warning('No tasks selected', 'Select at least one task for batch processing')
      return
    }
    this.dispatcherApi.batchAction(ids, action, this.actionComment).subscribe({
      next: () => {
        this.toastService.success('Batch processed', `${ids.length} tasks ${action.toLowerCase()}d`)
        this.closeActionMenu()
        this.selectedIds.set([])
        this.loadTasks()
      }
    })
  }

  statusClass(status: string): string {
    return statusBadgeClass(status)
  }

  summary() {
    const items = this.tasks()?.items ?? []
    const pending = items.filter((item) => item.status === 'PENDING').length
    const underReview = items.filter((item) => item.status === 'UNDER_REVIEW').length
    const overdue = items.filter((item) => Date.now() > new Date(item.updatedAt).getTime() + 24 * 60 * 60 * 1000).length
    return { pending, underReview, overdue }
  }

  workflowStepClass(step: string, current: string): string {
    const order = ['PENDING', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'RETURNED']
    const currentIndex = order.indexOf(current)
    const stepIndex = order.indexOf(step)
    if (current === step) {
      return 'bg-blue-700 text-white'
    }
    if (stepIndex >= 0 && stepIndex < currentIndex) {
      return 'bg-emerald-600 text-white'
    }
    return 'bg-slate-200 text-slate-600'
  }

  deadlineFrom(task: TaskItem): string {
    const submitted = new Date(task.submittedAt).getTime()
    return new Date(submitted + 24 * 60 * 60 * 1000).toISOString()
  }
}
