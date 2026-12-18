import { Component, inject } from '@angular/core';
import { LecturaOficiosComponent } from '../../../shared/components/lectura-oficios/lectura-oficios.component';
import { LecturaOficiosConfig } from '../../../shared/components/lectura-oficios/lectura-oficios-config.model';
import { LecturaManualOficiosService ,TipoDocumento} from '../../services/lao/lectura-automatica-oficios.service';

@Component({
  selector: 'app-lectura-manual-oficios',
  standalone: true,
  imports: [LecturaOficiosComponent],
  templateUrl: './lectura-manual-oficios.component.html',
  //template: `<app-lectura-oficios [config]="config"></app-lectura-oficios>`
})
export class LecturaManualOficiosComponent {
  private svc = inject(LecturaManualOficiosService);

  config: LecturaOficiosConfig = {
    title: 'Lectura Automática - EMBARGOS',
    submitText: 'Leer Oficios',
    dateLabel: 'Fecha del proceso',
    tipoDocumento: 'EMBARGO',
     run: (rutaCarpeta: string, tipoDocumento: TipoDocumento) =>
      this.svc.flowProcess(rutaCarpeta, tipoDocumento)
  };
}
