import { ChangeDetectionStrategy, Component, Input } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-module-card',
  standalone: true,
  imports: [MatIconModule],
  template: `
    <article class="card"><span class="icon"><mat-icon aria-hidden="true">{{ icon }}</mat-icon></span>
      <div><h3>{{ title }}</h3><p>{{ description }}</p></div><span class="tag">Próximamente</span>
    </article>`,
  styles: [`
    .card { background: var(--st-surface); border: 1px solid var(--st-border); border-radius: var(--st-radius-md); display: grid; gap: .85rem; grid-template-columns: auto 1fr; min-height: 144px; padding: 1.15rem; position: relative; transition: box-shadow .18s ease, transform .18s ease; }
    .card:hover { box-shadow: var(--st-shadow-sm); transform: translateY(-2px); }.icon { align-items: center; background: #e8f5f4; border-radius: 10px; color: var(--st-accent-600); display: inline-flex; height: 40px; justify-content: center; width: 40px; }
    h3 { font-size: 1rem; margin: .1rem 0 .35rem; } p { color: var(--st-text-muted); font-size: .86rem; line-height: 1.45; margin: 0; }.tag { bottom: 1rem; color: var(--st-text-muted); font-size: .72rem; font-weight: 600; letter-spacing: .02em; position: absolute; right: 1rem; text-transform: uppercase; }
  `],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ModuleCardComponent {
  @Input({ required: true }) title = '';
  @Input({ required: true }) description = '';
  @Input({ required: true }) icon = 'widgets';
}
