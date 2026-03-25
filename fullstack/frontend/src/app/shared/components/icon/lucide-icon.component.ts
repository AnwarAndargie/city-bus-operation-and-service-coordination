import { CommonModule } from '@angular/common'
import { Component, Input } from '@angular/core'
import { DomSanitizer, SafeHtml } from '@angular/platform-browser'
import { resolveLucideIconNode } from '../../utils/lucide.util'

@Component({
  selector: 'bus-lucide-icon',
  standalone: true,
  imports: [CommonModule],
  template: `<span class="inline-flex" [innerHTML]="renderedSvg"></span>`
})
export class LucideIconComponent {
  @Input({ required: true }) name = ''
  @Input() size = 18
  @Input() strokeWidth = 2
  @Input() className = 'text-current'

  constructor(private readonly sanitizer: DomSanitizer) {}

  get renderedSvg(): SafeHtml {
    const iconNode = resolveLucideIconNode(this.name)
    if (!iconNode) {
      return ''
    }
    const svgBody = iconNode
      .map(([tag, attrs]) => {
        const serializedAttrs = Object.entries(attrs)
          .map(([key, value]) => `${key}="${value}"`)
          .join(' ')
        return `<${tag} ${serializedAttrs}></${tag}>`
      })
      .join('')
    const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="${this.size}" height="${this.size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="${this.strokeWidth}" stroke-linecap="round" stroke-linejoin="round" class="${this.className}">${svgBody}</svg>`
    return this.sanitizer.bypassSecurityTrustHtml(svg)
  }
}
