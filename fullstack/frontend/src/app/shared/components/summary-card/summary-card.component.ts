import { CommonModule } from '@angular/common'
import { Component, Input } from '@angular/core'

@Component({
  selector: 'bus-summary-card',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './summary-card.component.html'
})
export class SummaryCardComponent {
  @Input({ required: true }) title = ''
  @Input({ required: true }) value = ''
  @Input() hint = ''
}
