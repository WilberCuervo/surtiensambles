import { Component, inject } from '@angular/core';
import { LecturaOficiosComponent } from '../../../shared/components/lectura-oficios/lectura-oficios.component';
import { LecturaOficiosConfig } from '../../../shared/components/lectura-oficios/lectura-oficios-config.model';
import { LecturaManualOficiosService ,TipoDocumento} from '../../services/lao/lectura-automatica-oficios.service';

@Component({
  selector: 'app-lectura-automatica-traslados',
  imports: [LecturaOficiosComponent],
  templateUrl: './lectura-automatica-traslados.component.html',
  styleUrl: './lectura-automatica-traslados.component.scss'
})
export class LecturaAutomaticaTrasladosComponent {
  private svc = inject(LecturaManualOficiosService);

  config: LecturaOficiosConfig = {
    title: 'Lectura Automática - TRASLADOS',
    submitText: 'Leer Oficios',
    dateLabel: 'Fecha del proceso',
    tipoDocumento: 'TRASLADO',
     run: (rutaCarpeta: string, tipoDocumento: TipoDocumento) =>
      this.svc.flowProcess(rutaCarpeta, tipoDocumento)
  };

}
