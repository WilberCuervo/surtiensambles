import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterModule } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { MatListModule } from '@angular/material/list';
import { MatIconModule } from '@angular/material/icon';
import { MatButtonModule } from '@angular/material/button';
import { MatExpansionModule } from '@angular/material/expansion';

interface MenuItem {
  label: string;
  icon: string;
  path?: string;
  roles: string[]; // Lista de roles que pueden ver este ítem
  children?: MenuItem[];
}

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [CommonModule, RouterModule, MatListModule, MatIconModule, MatButtonModule,MatExpansionModule],
  templateUrl: './sidebar.component.html',
  styleUrls: ['./sidebar.component.css']
})
export class SidebarComponent {
  private authService = inject(AuthService);
  authorities = this.authService.getAuthorities();

  // Aquí defines todas las opciones posibles
 menuItems: MenuItem[] = [
  {
    label: 'Dashboard',
    icon: 'dashboard',
    path: '/dashboard',
    roles: ['ROLE_Admin', 'ROLE_User']
  },
  {
    label: 'Productos',
    icon: 'inventory',
    roles: ['ROLE_Admin'],
    children: [
      { label: 'Lista de Productos', icon: 'list', path: '/products', roles: ['ROLE_Admin'] },
      { label: 'Nuevo Producto', icon: 'add_box', path: '/products/new', roles: ['ROLE_Admin'] }
    ]
  },
  {
    label: 'Ver Clientes',
    icon: 'group',
    path: '/clients',
    roles: ['ROLE_User']
  },
  {
    label: 'Reportes',
    icon: 'bar_chart',
    path: '/reports',
    roles: ['report_viewer']
  },
  {
    label: 'Configuración',
    icon: 'settings',
    children: [
      { label: 'General', icon: 'tune', path: '/settings/general', roles: ['ROLE_Admin'] },
      { label: 'Usuarios', icon: 'manage_accounts', path: '/settings/users', roles: ['ROLE_Admin'] }
    ],
    roles: ['ROLE_Admin']
  },
  {
      label: 'Cargue de Oficios',
      icon: 'file_upload',
      children: [
        { label: 'Cargar Oficios PDF', icon: 'upload_file', path: '/cargue-oficios', roles: ['ROLE_Admin','ROLE_Soporte'] }        
      ],
      roles: ['ROLE_Admin','ROLES_Soporte']
  },
  {
    label: 'Clasificacion Automatica Oficios',
    icon: 'fact_check',
    children: [
      { label: 'Clasificar Oficios', icon: 'stars', path: '/clasificacion-automatica-oficios', roles: ['ROLE_Admin','ROLES_Soporte'] }      
    ],
    roles: ['ROLE_Admin','ROLES_Soporte']
  },
  /*{
    label: 'Lectura Manual Oficios',
    icon: 'description',
    path: '/lectura-manual-oficios',
    roles: ['ROLE_Admin']
  }*/
 {
    label: 'Lectura Automatica Oficios',
    icon: 'assignment',
    children: [
      { label: 'Lao Embargos', icon: 'description', path: '/lectura-manual-oficios', roles: ['ROLE_Admin','ROLES_Soporte']},
      { label: 'Lao Desembargos', icon: 'assignment_add', path: '/lectura-automatica-desembargos', roles: ['ROLE_Admin','ROLES_Soporte']},
      { label: 'Lao Reiteraciones', icon: 'find_in_page', path: '/lectura-automatica-reiteraciones', roles: ['ROLE_Admin','ROLES_Soporte'] },
      { label: 'Lao Traslados', icon: 'move_to_inbox', path: '/lectura-automatica-traslados', roles: ['ROLE_Admin','ROLES_Soporte']}

    ],
    roles: ['ROLE_Admin','ROLES_Soporte']
  },

  {
      label: 'Verificación LAO',
      icon: 'task_alt',
      children: [
        { label: 'Verificación Embargos', icon: 'gavel', path: '/verificacion-embargos', roles: ['ROLE_Admin','ROLES_Soporte'] },
        { label: 'Verificación Desembargos', icon: 'done_outline', path: '/verificacion-desembargos', roles: ['ROLE_Admin','ROLES_Soporte']},
        { label: 'Verificación Reiteraciones', icon: 'repeat', path: '/verificacion-reiteraciones', roles: ['ROLE_Admin','ROLES_Soporte'] },
        { label: 'Verificación Traslados', icon: 'swap_horiz', path: '/verificacion-traslados', roles: ['ROLE_Admin','ROLES_Soporte']}
      ],
      roles: ['ROLE_Admin','ROLES_Soporte']
    }
  

];


  // Filtramos según roles del token
  /*get filteredMenuItems(): MenuItem[] {    
    return this.menuItems;
  
  }*/

  get filteredMenuItems(): MenuItem[] {    
    return this.menuItems.filter(item =>
      item.roles.some(role => this.authorities.includes(role))     
    );
    
  }

/*hasRole(allowedRoles: string[]): boolean {
  return allowedRoles.some(role => true);
}*/

hasRole(allowedRoles: string[]): boolean {
  return allowedRoles.some(role => this.authorities.includes(role));
}


}
