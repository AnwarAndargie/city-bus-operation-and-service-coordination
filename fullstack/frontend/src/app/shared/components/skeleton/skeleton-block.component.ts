import { CommonModule } from '@angular/common'
import { Component, Input } from '@angular/core'

@Component({
  selector: 'bus-skeleton',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="grid gap-3" [style.gridTemplateColumns]="columns">
      <div *ngFor="let _ of slots" class="h-20 animate-pulse rounded-xl bg-slate-200/80"></div>
    </div>
  `
})
export class SkeletonBlockComponent {
  @Input() count = 3
  @Input() columns = 'repeat(auto-fit,minmax(200px,1fr))'

  get slots(): number[] {
    return Array.from({ length: this.count }, (_, index) => index)
  }
}
