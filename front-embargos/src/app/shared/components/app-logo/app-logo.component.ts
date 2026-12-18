import { ChangeDetectionStrategy, Component, Input } from '@angular/core';

@Component({
  selector: 'app-logo',
  standalone: true,
  template: `
    <span class="mark" aria-hidden="true"><span></span><span></span><span></span></span>
    @if (!compact) { <span class="wordmark">Surtiensambles</span> }
  `,
  styles: [`
    :host { align-items: center; color: inherit; display: inline-flex; gap: .72rem; min-width: 0; }
    .mark { background: #fff; border-radius: 11px; display: grid; gap: 3px; grid-template-columns: repeat(3, 5px); height: 30px; padding: 7px; width: 30px; }
    .mark span { background: var(--st-accent-500); border-radius: 3px; display: block; }
    .mark span:nth-child(2) { background: var(--st-primary-700); transform: translateY(4px); }
    .mark span:nth-child(3) { background: #d6f3ef; transform: translateY(-3px); }
    .wordmark { font-size: 1.05rem; font-weight: 700; letter-spacing: -.02em; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AppLogoComponent {
  @Input() compact = false;
}
