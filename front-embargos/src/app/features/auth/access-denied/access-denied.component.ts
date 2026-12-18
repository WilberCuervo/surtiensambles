import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatIconModule } from '@angular/material/icon';

@Component({
  selector: 'app-access-denied',
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatCardModule, MatIconModule],
  template: `
    <mat-card class="denied">
      <mat-card-header><mat-icon mat-card-avatar>lock</mat-icon><mat-card-title>Acceso denegado</mat-card-title></mat-card-header>
      <mat-card-content><p>No tienes autorización para acceder a esta sección.</p></mat-card-content>
      <mat-card-actions><a mat-flat-button routerLink="/app/dashboard">Volver al dashboard</a></mat-card-actions>
    </mat-card>
  `,
  styles: ['.denied { max-width: 560px; margin: 32px auto; padding: 16px; }']
})
export class AccessDeniedComponent {}
