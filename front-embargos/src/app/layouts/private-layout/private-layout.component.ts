import { Component, OnDestroy } from '@angular/core';
import { NgIf } from '@angular/common';
import { RouterOutlet } from '@angular/router';
import { PrivateHeaderComponent } from './private-header.component';
import { PrivateSidebarComponent } from './private-sidebar.component';

@Component({
  selector: 'app-private-layout',
  standalone: true,
  imports: [NgIf, RouterOutlet, PrivateHeaderComponent, PrivateSidebarComponent],
  template: `
    <div class="private-layout" [class.sidebar-collapsed]="sidebarCollapsed">
      <app-private-sidebar [collapsed]="sidebarCollapsed" [mobileOpen]="mobileOpen" (navigate)="closeMobileMenu()" />
      <button *ngIf="mobileOpen" class="backdrop" type="button" aria-label="Cerrar navegación" (click)="closeMobileMenu()"></button>
      <div class="workspace">
        <app-private-header (menuToggle)="toggleNavigation()" />
        <main class="content" id="main-content"><router-outlet /></main>
      </div>
    </div>
  `,
  styles: [`
    .private-layout { min-height:100vh; display:grid; grid-template-columns:var(--st-sidebar-width) minmax(0,1fr); background:var(--st-bg); } .private-layout.sidebar-collapsed { grid-template-columns:var(--st-sidebar-collapsed) minmax(0,1fr); }
    app-private-sidebar { min-width:0; } .workspace { min-width:0; } .content { min-height:calc(100vh - var(--st-header-height)); padding:32px; } .backdrop { display:none; }
    @media (max-width: 900px) { .private-layout, .private-layout.sidebar-collapsed { display:block; } .content { padding:24px; } .backdrop { display:block; position:fixed; z-index:10; inset:0; border:0; background:rgba(9,47,74,.38); } }
    @media (max-width: 640px) { .content { padding:18px 16px 26px; } }
  `]
})
export class PrivateLayoutComponent implements OnDestroy {
  sidebarCollapsed = false;
  mobileOpen = false;
  private readonly mediaQuery = window.matchMedia('(max-width: 900px)');
  private readonly mediaChangeListener = () => { if (!this.mediaQuery.matches) this.mobileOpen = false; };

  constructor() { this.mediaQuery.addEventListener('change', this.mediaChangeListener); }

  toggleNavigation(): void {
    if (this.mediaQuery.matches) { this.mobileOpen = !this.mobileOpen; return; }
    this.sidebarCollapsed = !this.sidebarCollapsed;
  }

  closeMobileMenu(): void { this.mobileOpen = false; }
  ngOnDestroy(): void { this.mediaQuery.removeEventListener('change', this.mediaChangeListener); }
}
