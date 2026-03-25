import { CommonModule } from '@angular/common'
import { Component, OnInit, signal } from '@angular/core'
import { FormsModule } from '@angular/forms'
import { ActivatedRoute, Router } from '@angular/router'
import { AdminApiService } from '../../api/admin-api.service'
import { DictionaryItem, IntegrationJob, PageResponse, SortingWeight, Template } from '../../api/models'
import { ModalComponent } from '../../shared/components/modal/modal.component'
import { SkeletonBlockComponent } from '../../shared/components/skeleton/skeleton-block.component'
import { SummaryCardComponent } from '../../shared/components/summary-card/summary-card.component'
import { LucideIconComponent } from '../../shared/components/icon/lucide-icon.component'
import { ToastService } from '../../shared/services/toast.service'
import { canMoveNext, canMovePrev, paginateItems } from '../../shared/utils/pagination.util'
import { statusBadgeClass } from '../../shared/utils/status-badge.util'

type AdminSection = 'dashboard' | 'templates' | 'weights' | 'dictionaries' | 'integration'

@Component({
  selector: 'bus-admin-page',
  standalone: true,
  imports: [CommonModule, FormsModule, SummaryCardComponent, ModalComponent, SkeletonBlockComponent, LucideIconComponent],
  templateUrl: './admin.page.html'
})
export class AdminPage implements OnInit {
  readonly section = signal<AdminSection>('dashboard')
  readonly loading = signal(false)
  readonly error = signal('')

  readonly templates = signal<Template[]>([])
  readonly sorting = signal<SortingWeight[]>([])
  readonly dictionaries = signal<DictionaryItem[]>([])
  readonly jobs = signal<PageResponse<IntegrationJob> | null>(null)

  readonly templatePage = signal(1)
  readonly dictionaryPage = signal(1)
  readonly sortingPage = signal(1)
  readonly jobsPage = signal(1)
  readonly tableSize = 8

  readonly templateModalOpen = signal(false)
  readonly dictionaryModalOpen = signal(false)
  readonly openActionMenu = signal<string | null>(null)

  editingTemplateId: number | null = null
  editingDictionaryId: number | null = null

  templateForm: Omit<Template, 'id'> = {
    code: '',
    title: '',
    body: '',
    sensitivityLevel: 'LOW',
    enabled: true
  }

  dictionaryForm: Omit<DictionaryItem, 'id'> = {
    dictionaryType: '',
    dictionaryKey: '',
    dictionaryValue: '',
    enabled: true
  }

  sortingForm = {
    frequencyPriorityWeight: 0.6,
    stopPopularityWeight: 0.4,
    versionComment: ''
  }

  importForm = {
    sourceType: 'JSON',
    payload: ''
  }

  constructor(
    private readonly adminApi: AdminApiService,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.url.subscribe((segments) => {
      const key = segments[segments.length - 1]?.path
      if (key === 'templates' || key === 'weights' || key === 'dictionaries' || key === 'integration') {
        this.section.set(key)
      } else {
        this.section.set('dashboard')
      }
    })
    this.reloadAll()
  }

  navigate(section: AdminSection): void {
    this.section.set(section)
    this.router.navigateByUrl(`/admin/${section}`)
  }

  reloadAll(): void {
    this.loading.set(true)
    this.error.set('')
    this.adminApi.templates().subscribe({ next: (data) => this.templates.set(data) })
    this.adminApi.sortingWeights().subscribe({
      next: (data) => {
        this.sorting.set(data)
        if (data[0]) {
          this.sortingForm.frequencyPriorityWeight = data[0].frequencyPriorityWeight
          this.sortingForm.stopPopularityWeight = data[0].stopPopularityWeight
          this.sortingForm.versionComment = data[0].versionComment ?? ''
        }
      }
    })
    this.adminApi.dictionaries().subscribe({ next: (data) => this.dictionaries.set(data) })
    this.adminApi.integrationJobs(this.jobsPage(), this.tableSize).subscribe({
      next: (data) => {
        this.jobs.set(data)
        this.loading.set(false)
      },
      error: (err: Error) => {
        this.error.set(err.message)
        this.loading.set(false)
      }
    })
  }

  openCreateTemplate(): void {
    this.editingTemplateId = null
    this.templateForm = { code: '', title: '', body: '', sensitivityLevel: 'LOW', enabled: true }
    this.templateModalOpen.set(true)
  }

  openEditTemplate(item: Template): void {
    this.editingTemplateId = item.id
    this.templateForm = {
      code: item.code,
      title: item.title,
      body: item.body,
      sensitivityLevel: item.sensitivityLevel,
      enabled: item.enabled
    }
    this.templateModalOpen.set(true)
  }

  saveTemplate(): void {
    const action$ = this.editingTemplateId
      ? this.adminApi.updateTemplate(this.editingTemplateId, this.templateForm)
      : this.adminApi.createTemplate(this.templateForm)
    action$.subscribe({
      next: () => {
        this.toastService.success('Template saved', this.templateForm.code)
        this.templateModalOpen.set(false)
        this.templatePage.set(1)
        this.reloadAll()
      }
    })
  }

  deleteTemplate(id: number): void {
    this.adminApi.deleteTemplate(id).subscribe({
      next: () => {
        this.toastService.warning('Template deleted', `ID ${id}`)
        this.openActionMenu.set(null)
        this.reloadAll()
      }
    })
  }

  openCreateDictionary(): void {
    this.editingDictionaryId = null
    this.dictionaryForm = { dictionaryType: '', dictionaryKey: '', dictionaryValue: '', enabled: true }
    this.dictionaryModalOpen.set(true)
  }

  openEditDictionary(item: DictionaryItem): void {
    this.editingDictionaryId = item.id
    this.dictionaryForm = {
      dictionaryType: item.dictionaryType,
      dictionaryKey: item.dictionaryKey,
      dictionaryValue: item.dictionaryValue,
      enabled: item.enabled
    }
    this.dictionaryModalOpen.set(true)
  }

  saveDictionary(): void {
    const action$ = this.editingDictionaryId
      ? this.adminApi.updateDictionary(this.editingDictionaryId, this.dictionaryForm)
      : this.adminApi.createDictionary(this.dictionaryForm)
    action$.subscribe({
      next: () => {
        this.toastService.success('Dictionary saved', this.dictionaryForm.dictionaryKey)
        this.dictionaryModalOpen.set(false)
        this.dictionaryPage.set(1)
        this.reloadAll()
      }
    })
  }

  deleteDictionary(id: number): void {
    this.adminApi.deleteDictionary(id).subscribe({
      next: () => {
        this.toastService.warning('Dictionary deleted', `ID ${id}`)
        this.openActionMenu.set(null)
        this.reloadAll()
      }
    })
  }

  toggleActionMenu(menuId: string): void {
    this.openActionMenu.set(this.openActionMenu() === menuId ? null : menuId)
  }

  saveWeights(): void {
    this.adminApi.updateSortingWeights(this.sortingForm).subscribe({
      next: () => {
        this.toastService.success('Weights updated', 'Search sorting formula updated')
        this.reloadAll()
      }
    })
  }

  runImport(): void {
    this.adminApi.importIntegration(this.importForm).subscribe({
      next: () => {
        this.toastService.success('Import started', 'Integration job created')
        this.importForm.payload = ''
        this.jobsPage.set(1)
        this.reloadAll()
      }
    })
  }

  pagedTemplates() {
    return paginateItems(this.templates(), this.templatePage(), this.tableSize)
  }

  pagedDictionaries() {
    return paginateItems(this.dictionaries(), this.dictionaryPage(), this.tableSize)
  }

  pagedSorting() {
    return paginateItems(this.sorting(), this.sortingPage(), this.tableSize)
  }

  changeTemplatePage(direction: 'next' | 'prev'): void {
    const pageData = this.pagedTemplates()
    if (direction === 'next' && canMoveNext(pageData.page, pageData.totalPages)) {
      this.templatePage.set(pageData.page + 1)
    }
    if (direction === 'prev' && canMovePrev(pageData.page)) {
      this.templatePage.set(pageData.page - 1)
    }
  }

  changeDictionaryPage(direction: 'next' | 'prev'): void {
    const pageData = this.pagedDictionaries()
    if (direction === 'next' && canMoveNext(pageData.page, pageData.totalPages)) {
      this.dictionaryPage.set(pageData.page + 1)
    }
    if (direction === 'prev' && canMovePrev(pageData.page)) {
      this.dictionaryPage.set(pageData.page - 1)
    }
  }

  changeSortingPage(direction: 'next' | 'prev'): void {
    const pageData = this.pagedSorting()
    if (direction === 'next' && canMoveNext(pageData.page, pageData.totalPages)) {
      this.sortingPage.set(pageData.page + 1)
    }
    if (direction === 'prev' && canMovePrev(pageData.page)) {
      this.sortingPage.set(pageData.page - 1)
    }
  }

  changeJobsPage(direction: 'next' | 'prev'): void {
    const page = this.jobs()?.page ?? 1
    const totalPages = this.jobs()?.totalPages ?? 1
    if (direction === 'next' && canMoveNext(page, totalPages)) {
      this.jobsPage.set(page + 1)
      this.reloadAll()
    }
    if (direction === 'prev' && canMovePrev(page)) {
      this.jobsPage.set(page - 1)
      this.reloadAll()
    }
  }

  summary() {
    return {
      templates: this.templates().length,
      dictionaries: this.dictionaries().length,
      jobs: this.jobs()?.total ?? 0
    }
  }

  statusClass(status: string): string {
    return statusBadgeClass(status)
  }
}
