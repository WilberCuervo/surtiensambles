import { Component } from '@angular/core';
import { NgFor } from '@angular/common';
import { MatIconModule } from '@angular/material/icon';
import { ModuleCardComponent } from '../../../shared/components/module-card/module-card.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [NgFor, MatIconModule, ModuleCardComponent],
  templateUrl: './dashboard.component.html',
  styleUrl: './dashboard.component.css'
})
export class DashboardComponent {
  readonly modules = [
    { title: 'Comercial', description: 'Productos, clientes y proveedores en una misma operación.', icon: 'storefront' },
    { title: 'Inventario', description: 'Visibilidad futura de existencias y movimientos por ubicación.', icon: 'warehouse' },
    { title: 'Operaciones', description: 'Pedidos, ventas y reservas con reglas de negocio por definir.', icon: 'assignment' },
    { title: 'Logística', description: 'Preparación para picking, despacho y movimientos controlados.', icon: 'local_shipping' },
    { title: 'Administración', description: 'Configuración y gobierno del ERP según los permisos reales.', icon: 'tune' },
    { title: 'Sincronización', description: 'Base preparada para una futura experiencia offline de nivel 2.', icon: 'sync' }
  ];
}
