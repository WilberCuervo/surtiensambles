import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-access-portal',
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule],
  template: `
    <section class="access-card" aria-labelledby="access-title">
      <span class="eyebrow">SURTIENSAMBLES</span>
      <h1 id="access-title">Accede a tu espacio de trabajo.</h1>
      <p>Inicia sesión para continuar. Si tu cuenta requiere verificación adicional, te pediremos un código de seguridad.</p>
      <a mat-flat-button routerLink="/login"><mat-icon aria-hidden="true">login</mat-icon> Iniciar sesión</a>
    </section>
  `,
  styles: [
    `.access-card { background: rgba(255,255,255,.94); border: 1px solid rgba(220,228,235,.9); border-radius: var(--st-radius-lg); box-shadow: var(--st-shadow-md); max-width: 625px; padding: clamp(2rem, 5vw, 4rem); }.eyebrow { color: var(--st-accent-600); font-size: .75rem; font-weight: 700; letter-spacing: .12em; } h1 { color: var(--st-primary-950); font-size: clamp(2rem, 5vw, 3.5rem); letter-spacing: -.04em; line-height: 1.05; margin: .75rem 0 1rem; } p { color: var(--st-text-muted); font-size: 1rem; line-height: 1.65; margin-bottom: 1.75rem; } a { --mdc-filled-button-container-color: var(--st-primary-800); --mdc-filled-button-label-text-color: #fff; border-radius: 9px; }`,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class AccessPortalComponent {}
