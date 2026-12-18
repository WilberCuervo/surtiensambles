import { Component, inject } from '@angular/core';
import { LecturaOficiosComponent } from '../../../shared/components/lectura-oficios/lectura-oficios.component';
import { LecturaOficiosConfig } from '../../../shared/components/lectura-oficios/lectura-oficios-config.model';
import { LecturaManualOficiosService ,TipoDocumento} from '../../services/lao/lectura-automatica-oficios.service';


@Component({
  selector: 'app-lectura-automatica-desembargos',
  standalone: true,
  imports: [LecturaOficiosComponent],
  templateUrl: './lectura-automatica-desembargos.component.html',
  styleUrl: './lectura-automatica-desembargos.component.scss'
})
export class LecturaAutomaticaDesembargosComponent {
  private svc = inject(LecturaManualOficiosService);

  config: LecturaOficiosConfig = {
    title: 'Lectura Automática - DESEMBARGOS',
    submitText: 'Leer Oficios',
    dateLabel: 'Fecha del proceso',
    tipoDocumento: 'DESEMBARGO',
     run: (rutaCarpeta: string, tipoDocumento: TipoDocumento) =>
      this.svc.flowProcess(rutaCarpeta, tipoDocumento)
  };
}
