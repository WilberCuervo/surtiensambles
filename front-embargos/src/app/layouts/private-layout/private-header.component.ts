import { AsyncPipe, NgIf } from '@angular/common';
import { Component, EventEmitter, Input, Output, inject } from '@angular/core';
import { Router } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { AuthService } from '../../core/services/auth.service';
import { StatusIndicatorComponent } from '../../shared/components/status-indicator/status-indicator.component';

@Component({
  selector: 'app-private-header',
  standalone: true,
  imports: [AsyncPipe, NgIf, MatButtonModule, MatIconModule, StatusIndicatorComponent],
  template: `
    <header class="header">
      <button mat-icon-button type="button" aria-label="Abrir o contraer navegación" (click)="menuToggle.emit()">
        <mat-icon>menu</mat-icon>
      </button>
      <div class="heading">
        <span class="eyebrow">Surtiensambles</span>
        <h1>{{ title }}</h1>
      </div>
      <div class="actions">
        <app-status-indicator />
        <div class="account" *ngIf="profile$ | async as profile; else unknownAccount">
          <mat-icon aria-hidden="true">account_circle</mat-icon>
          <span>{{ profile.username }}</span>
        </div>
        <ng-template #unknownAccount>
          <div class="account"><mat-icon aria-hidden="true">account_circle</mat-icon><span>Sesión no iniciada</span></div>
        </ng-template>
        <button mat-button type="button" (click)="logout()" [disabled]="isLoggingOut" aria-label="Cerrar sesión">
          <mat-icon aria-hidden="true">logout</mat-icon><span>Salir</span>
        </button>
      </div>
    </header>
  `,
  styles: [
    `.header { min-height: var(--st-header-height); display:flex; align-items:center; gap:16px; padding:0 28px; background:var(--st-surface); border-bottom:1px solid var(--st-border); } .heading { min-width:0; flex:1; } .eyebrow { color:var(--st-text-muted); font-size:.74rem; font-weight:700; letter-spacing:.08em; text-transform:uppercase; } h1 { margin:2px 0 0; color:var(--st-text); font-size:1.15rem; font-weight:700; } .actions { display:flex; align-items:center; gap:18px; } .account { display:flex; gap:7px; align-items:center; color:var(--st-text-muted); font-size:.84rem; white-space:nowrap; } @media (max-width: 640px) { .header { padding:0 16px; gap:10px; } .account span, button span { display:none; } .actions { gap:10px; } }`,
  ],
})
export class PrivateHeaderComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  @Input() title = 'Inicio';
  @Output() readonly menuToggle = new EventEmitter<void>();

  readonly profile$ = this.authService.profile$;
  isLoggingOut = false;

  logout(): void {
    if (this.isLoggingOut) return;
    this.isLoggingOut = true;
    const epoch = this.authService.getSessionEpoch();
    const finish = () => {
      this.isLoggingOut = false;
      if (this.authService.isCurrentEpoch(epoch + 1)) void this.router.navigateByUrl('/login');
    };
    this.authService.logout().subscribe({
      complete: finish,
      error: finish,
    });
  }
}
