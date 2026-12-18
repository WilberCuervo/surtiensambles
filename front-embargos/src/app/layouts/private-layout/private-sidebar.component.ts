import { Component, EventEmitter, inject, Input, Output } from '@angular/core';
import { AsyncPipe, NgFor, NgIf } from '@angular/common';
import { map } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { AuthorizationService } from '../../core/services/authorization.service';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationGroup } from '../../core/navigation/navigation.model';
import { AppLogoComponent } from '../../shared/components/app-logo/app-logo.component';

@Component({
  selector: 'app-private-sidebar',
  standalone: true,
  imports: [AsyncPipe, NgFor, NgIf, RouterLink, RouterLinkActive, MatButtonModule, MatIconModule, MatTooltipModule, AppLogoComponent],
  template: `
    <aside class="sidebar" [class.collapsed]="collapsed" [class.open]="mobileOpen" aria-label="Navegación principal">
      <div class="brand"><app-logo [compact]="collapsed && !mobileOpen" /></div>
      <nav>
        <section *ngFor="let group of visibleNavigation$ | async" class="group" [attr.aria-label]="group.label">
          <p class="group-label">{{ group.label }}</p>
          <ng-container *ngFor="let item of group.items">
            <a *ngIf="item.available; else future" class="nav-item" [routerLink]="item.route" routerLinkActive="active" (click)="navigate.emit()" [attr.aria-label]="item.label">
              <mat-icon aria-hidden="true">{{ item.icon }}</mat-icon><span>{{ item.label }}</span>
            </a>
            <ng-template #future><button class="nav-item future" type="button" [attr.aria-label]="item.label + ': módulo futuro'" [matTooltip]="item.description || 'Módulo futuro'" matTooltipPosition="right"><mat-icon aria-hidden="true">{{ item.icon }}</mat-icon><span>{{ item.label }}</span><small>Próx.</small></button></ng-template>
          </ng-container>
        </section>
      </nav>
    </aside>
  `,
  styles: [`
    .sidebar { width:var(--st-sidebar-width); height:100%; display:flex; flex-direction:column; overflow:auto; background:var(--st-primary-950); color:#e8f0f5; transition:width .2s ease, transform .2s ease; }
    .brand { min-height:var(--st-header-height); display:flex; align-items:center; padding:0 20px; border-bottom:1px solid rgba(255,255,255,.12); } nav { padding:16px 12px 24px; }
    .group { margin:0 0 22px; } .group-label { margin:0 10px 8px; color:#9fb8c7; font-size:.68rem; font-weight:700; letter-spacing:.09em; text-transform:uppercase; }
    .nav-item { width:100%; min-height:42px; display:flex; align-items:center; gap:12px; padding:0 10px; border:0; border-radius:var(--st-radius-sm); background:transparent; color:#dce9f0; cursor:pointer; text-align:left; text-decoration:none; font:inherit; font-size:.9rem; }
    .nav-item mat-icon { flex:0 0 24px; color:#a9c4d1; } .nav-item:hover, .nav-item:focus-visible { background:rgba(255,255,255,.1); color:#fff; outline:none; } .nav-item.active { background:var(--st-accent-600); color:#fff; font-weight:700; } .nav-item.active mat-icon { color:#fff; }
    .future { color:#a9c4d1; } .future small { margin-left:auto; color:#8caab9; font-size:.65rem; } .collapsed { width:var(--st-sidebar-collapsed); } .collapsed .brand { padding:0; justify-content:center; } .collapsed .group-label, .collapsed .nav-item span, .collapsed .nav-item small { display:none; } .collapsed .nav-item { justify-content:center; padding:0; }
    @media (max-width: 900px) { .sidebar { position:fixed; z-index:20; top:0; bottom:0; left:0; width:min(280px, 86vw); transform:translateX(-105%); box-shadow:var(--st-shadow-md); } .sidebar.open { transform:translateX(0); } .sidebar.collapsed { width:min(280px,86vw); } .sidebar.collapsed .brand { padding:0 20px; justify-content:flex-start; } .sidebar.collapsed .group-label, .sidebar.collapsed .nav-item span, .sidebar.collapsed .nav-item small { display:block; } .sidebar.collapsed .nav-item { justify-content:flex-start; padding:0 10px; } }
  `]
})
export class PrivateSidebarComponent {
  private readonly authorization = inject(AuthorizationService);
  private readonly auth = inject(AuthService);
  @Input() collapsed = false;
  @Input() mobileOpen = false;
  @Output() readonly navigate = new EventEmitter<void>();

  readonly navigation: NavigationGroup[] = [
    { label: 'Inicio', items: [{ label: 'Dashboard', icon: 'space_dashboard', route: '/app/dashboard', available: true }] },
    { label: 'Comercial', items: [{ label: 'Productos', icon: 'inventory_2', description: 'Módulo futuro' }, { label: 'Clientes', icon: 'groups', description: 'Módulo futuro' }, { label: 'Proveedores', icon: 'local_shipping', description: 'Módulo futuro' }] },
    { label: 'Operaciones', items: [{ label: 'Inventario', icon: 'warehouse', description: 'Módulo futuro' }, { label: 'Pedidos', icon: 'shopping_cart', description: 'Módulo futuro' }, { label: 'Ventas', icon: 'point_of_sale', description: 'Módulo futuro' }, { label: 'Reservas', icon: 'bookmark', description: 'Módulo futuro' }] },
    { label: 'Logística', items: [{ label: 'Movimientos entre tiendas', icon: 'swap_horiz', description: 'Módulo futuro' }, { label: 'Picking', icon: 'checklist', description: 'Módulo futuro' }, { label: 'Despachos', icon: 'outbox', description: 'Módulo futuro' }] },
    { label: 'Administración', items: [{ label: 'Configuración', icon: 'settings', description: 'Módulo futuro' }, { label: 'Administración', icon: 'admin_panel_settings', description: 'Módulo futuro' }] }
  ];

  readonly visibleNavigation$ = this.authorization.changes$.pipe(map(() => {
    if (!this.auth.isLoggedInSync()) return [];
    return this.navigation.map(group => ({ ...group, items: group.items.filter(item =>
      item.route ? this.authorization.allowsMenuRoute(item.route) : !item.available) }))
      .filter(group => group.items.length > 0);
  }));
}
