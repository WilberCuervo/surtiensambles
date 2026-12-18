import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AppLogoComponent } from '../../shared/components/app-logo/app-logo.component';

@Component({
  selector: 'app-public-layout', standalone: true, imports: [RouterOutlet, AppLogoComponent],
  template: `<main class="public-layout"><header><app-logo></app-logo><span>Gestión empresarial</span></header><section class="public-content"><router-outlet></router-outlet></section><footer>Surtiensambles · Plataforma empresarial</footer></main>`,
  styles: [`
    .public-layout { background: linear-gradient(135deg, #edf7f8 0%, #f7fafc 52%, #eef3f8 100%); display: grid; grid-template-rows: auto 1fr auto; min-height: 100vh; padding: clamp(1.25rem, 3vw, 3rem); }
    header { align-items: center; color: var(--st-primary-900); display: flex; justify-content: space-between; } header > span { color: var(--st-text-muted); font-size: .88rem; }.public-content { align-items: center; display: flex; justify-content: center; padding: 2rem 0; } footer { color: var(--st-text-muted); font-size: .78rem; text-align: center; }
    @media (max-width: 540px) { .public-layout { padding: 1.25rem; } header > span { display: none; } }
  `], changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PublicLayoutComponent {}
