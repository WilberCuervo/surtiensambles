import { Component, inject } from '@angular/core';
import { LecturaOficiosComponent } from '../../../shared/components/lectura-oficios/lectura-oficios.component';
import { LecturaOficiosConfig } from '../../../shared/components/lectura-oficios/lectura-oficios-config.model';
import { LecturaManualOficiosService ,TipoDocumento} from '../../services/lao/lectura-automatica-oficios.service';


@Component({
  selector: 'app-lectura-automatica-reiteraciones',
  imports: [LecturaOficiosComponent],
  templateUrl: './lectura-automatica-reiteraciones.component.html',
  styleUrl: './lectura-automatica-reiteraciones.component.scss'
})
export class LecturaAutomaticaReiteracionesComponent {
private svc = inject(LecturaManualOficiosService);

  config: LecturaOficiosConfig = {
    title: 'Lectura Automática -  REITERACIONES',
    submitText: 'Leer Oficios',
    dateLabel: 'Fecha del proceso',
    tipoDocumento: 'REITERACIONES',
     run: (rutaCarpeta: string, tipoDocumento: TipoDocumento) =>
      this.svc.flowProcess(rutaCarpeta, tipoDocumento)
  };
}
