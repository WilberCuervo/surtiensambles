import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-status-indicator',
  standalone: true,
  imports: [MatIconModule],
  template: `<span class="indicator"><span class="dot"></span><mat-icon aria-hidden="true">cloud_queue</mat-icon><span>{{ label }}</span></span>`,
  styles: [`
    .indicator { align-items: center; background: var(--st-surface-muted); border: 1px solid var(--st-border); border-radius: 999px; color: var(--st-text-muted); display: inline-flex; font-size: .78rem; gap: .35rem; padding: .35rem .65rem; white-space: nowrap; }
    mat-icon { font-size: 16px; height: 16px; width: 16px; }.dot { background: var(--st-warning); border-radius: 50%; height: 7px; width: 7px; }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatusIndicatorComponent { @Input() label = 'Conectividad por integrar'; }
