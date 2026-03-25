import { CommonModule } from '@angular/common'
import { Component, OnInit, signal } from '@angular/core'
import { FormsModule } from '@angular/forms'
import { ActivatedRoute, Router } from '@angular/router'
import { PassengerApiService } from '../../api/passenger-api.service'
import {
  MessageItem,
  NotificationPreference,
  PageResponse,
  ReservationItem,
  SearchResultItem,
  SearchSuggestion
} from '../../api/models'
import { ModalComponent } from '../../shared/components/modal/modal.component'
import { SkeletonBlockComponent } from '../../shared/components/skeleton/skeleton-block.component'
import { SummaryCardComponent } from '../../shared/components/summary-card/summary-card.component'
import { LucideIconComponent } from '../../shared/components/icon/lucide-icon.component'
import { ToastService } from '../../shared/services/toast.service'
import { canMoveNext, canMovePrev } from '../../shared/utils/pagination.util'
import { statusBadgeClass } from '../../shared/utils/status-badge.util'

type PassengerSection = 'dashboard' | 'search' | 'reservations' | 'preferences' | 'messages'

@Component({
  selector: 'bus-passenger-page',
  standalone: true,
  imports: [CommonModule, FormsModule, SummaryCardComponent, ModalComponent, SkeletonBlockComponent, LucideIconComponent],
  templateUrl: './passenger.page.html'
})
export class PassengerPage implements OnInit {
  readonly section = signal<PassengerSection>('dashboard')

  query = ''
  searchLoading = signal(false)
  searchError = signal('')
  suggestions = signal<SearchSuggestion[]>([])
  results = signal<PageResponse<SearchResultItem> | null>(null)
  searchPage = signal(1)
  readonly searchSize = 10

  reservationsLoading = signal(false)
  reservations = signal<PageResponse<ReservationItem> | null>(null)
  reservationsPage = signal(1)
  readonly reservationsSize = 10

  prefLoading = signal(false)
  prefError = signal('')
  preference = signal<NotificationPreference | null>(null)

  messagesLoading = signal(false)
  messagesError = signal('')
  messages = signal<PageResponse<MessageItem> | null>(null)
  messagesPage = signal(1)
  readonly messagesSize = 10

  reserveModalOpen = signal(false)
  selectedResult = signal<SearchResultItem | null>(null)
  reservationTime = ''

  messageModalOpen = signal(false)
  selectedMessage = signal<MessageItem | null>(null)
  openActionMenu = signal<string | null>(null)

  constructor(
    private readonly passengerApi: PassengerApiService,
    private readonly route: ActivatedRoute,
    private readonly router: Router,
    private readonly toastService: ToastService
  ) {}

  ngOnInit(): void {
    this.route.url.subscribe((segments) => {
      const key = segments[segments.length - 1]?.path
      if (key === 'search') {
        this.section.set('search')
      } else if (key === 'reservations') {
        this.section.set('reservations')
      } else if (key === 'preferences') {
        this.section.set('preferences')
      } else if (key === 'messages') {
        this.section.set('messages')
      } else {
        this.section.set('dashboard')
      }
    })
    this.refreshAll()
  }

  navigate(section: PassengerSection): void {
    this.section.set(section)
    this.router.navigateByUrl(`/passenger/${section}`)
  }

  onQueryInput(): void {
    const value = this.query.trim()
    if (!value) {
      this.suggestions.set([])
      return
    }
    this.passengerApi.suggestions(value, 8).subscribe({
      next: (data) => this.suggestions.set(data),
      error: () => this.suggestions.set([])
    })
  }

  runSearch(): void {
    this.searchPage.set(1)
    this.fetchSearch()
  }

  changeSearchPage(direction: 'next' | 'prev'): void {
    const page = this.results()?.page ?? 1
    const totalPages = this.results()?.totalPages ?? 1
    if (direction === 'next' && canMoveNext(page, totalPages)) {
      this.searchPage.set(page + 1)
      this.fetchSearch()
    }
    if (direction === 'prev' && canMovePrev(page)) {
      this.searchPage.set(page - 1)
      this.fetchSearch()
    }
  }

  changeReservationsPage(direction: 'next' | 'prev'): void {
    const page = this.reservations()?.page ?? 1
    const totalPages = this.reservations()?.totalPages ?? 1
    if (direction === 'next' && canMoveNext(page, totalPages)) {
      this.reservationsPage.set(page + 1)
      this.loadReservations()
    }
    if (direction === 'prev' && canMovePrev(page)) {
      this.reservationsPage.set(page - 1)
      this.loadReservations()
    }
  }

  changeMessagesPage(direction: 'next' | 'prev'): void {
    const page = this.messages()?.page ?? 1
    const totalPages = this.messages()?.totalPages ?? 1
    if (direction === 'next' && canMoveNext(page, totalPages)) {
      this.messagesPage.set(page + 1)
      this.loadMessages()
    }
    if (direction === 'prev' && canMovePrev(page)) {
      this.messagesPage.set(page - 1)
      this.loadMessages()
    }
  }

  private fetchSearch(): void {
    const value = this.query.trim()
    if (!value) {
      this.searchError.set('Enter route, stop, or keyword to search')
      return
    }
    this.searchLoading.set(true)
    this.searchError.set('')
    this.passengerApi.search(value, this.searchPage(), this.searchSize).subscribe({
      next: (data) => {
        this.results.set(data)
        this.searchLoading.set(false)
      },
      error: (err: Error) => {
        this.searchError.set(err.message)
        this.searchLoading.set(false)
      }
    })
  }

  useSuggestion(item: SearchSuggestion): void {
    this.query = item.display
    this.suggestions.set([])
    this.runSearch()
  }

  toggleActionMenu(menuId: string): void {
    this.openActionMenu.set(this.openActionMenu() === menuId ? null : menuId)
  }

  closeActionMenu(): void {
    this.openActionMenu.set(null)
  }

  openReserve(item: SearchResultItem): void {
    this.selectedResult.set(item)
    const nowPlus30 = new Date(Date.now() + 30 * 60 * 1000)
    this.reservationTime = nowPlus30.toISOString().slice(0, 16)
    this.reserveModalOpen.set(true)
  }

  reserve(): void {
    const item = this.selectedResult()
    if (!item) {
      return
    }
    if (!this.reservationTime) {
      this.toastService.warning('Schedule required', 'Select a reservation time first')
      return
    }
    const routeNumber = item.routeNumbers[0]
    this.passengerApi
      .createReservation({
        stopId: item.stopId,
        routeNumber,
        scheduledStartTime: new Date(this.reservationTime).toISOString()
      })
      .subscribe({
        next: () => {
          this.toastService.success('Reservation created', `${item.stopName} on route ${routeNumber}`)
          this.closeActionMenu()
          this.reserveModalOpen.set(false)
          this.reservationsPage.set(1)
          this.loadReservations()
        }
      })
  }

  savePreference(): void {
    const value = this.preference()
    if (!value) {
      return
    }
    this.prefLoading.set(true)
    this.passengerApi.updatePreferences(value).subscribe({
      next: (data) => {
        this.preference.set(data)
        this.prefLoading.set(false)
        this.toastService.success('Preferences updated', 'Notification settings saved')
      },
      error: (err: Error) => {
        this.prefLoading.set(false)
        this.prefError.set(err.message)
      }
    })
  }

  markRead(messageId: number): void {
    this.passengerApi.markRead(messageId).subscribe({
      next: () => {
        this.toastService.success('Message updated', 'Marked as read')
        this.closeActionMenu()
        this.loadMessages()
      }
    })
  }

  openMessage(item: MessageItem): void {
    this.selectedMessage.set(item)
    this.messageModalOpen.set(true)
  }

  statusClass(status: string): string {
    return statusBadgeClass(status)
  }

  summaryCards() {
    return {
      results: this.results()?.total ?? 0,
      reservations: this.reservations()?.total ?? 0,
      unread: this.messages()?.items.filter((msg) => msg.status === 'UNREAD').length ?? 0
    }
  }

  private refreshAll(): void {
    this.loadReservations()
    this.loadPreferences()
    this.loadMessages()
  }

  private loadReservations(): void {
    this.reservationsLoading.set(true)
    this.passengerApi.reservations(this.reservationsPage(), this.reservationsSize).subscribe({
      next: (data) => {
        this.reservations.set(data)
        this.reservationsLoading.set(false)
      },
      error: () => this.reservationsLoading.set(false)
    })
  }

  private loadPreferences(): void {
    this.prefLoading.set(true)
    this.prefError.set('')
    this.passengerApi.getPreferences().subscribe({
      next: (data) => {
        this.preference.set({ ...data })
        this.prefLoading.set(false)
      },
      error: (err: Error) => {
        this.prefLoading.set(false)
        this.prefError.set(err.message)
      }
    })
  }

  private loadMessages(): void {
    this.messagesLoading.set(true)
    this.messagesError.set('')
    this.passengerApi.messages(this.messagesPage(), this.messagesSize).subscribe({
      next: (data) => {
        this.messages.set(data)
        this.messagesLoading.set(false)
      },
      error: (err: Error) => {
        this.messagesError.set(err.message)
        this.messagesLoading.set(false)
      }
    })
  }
}
