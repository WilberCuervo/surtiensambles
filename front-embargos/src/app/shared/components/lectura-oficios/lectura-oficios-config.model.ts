// src/app/shared/components/lectura-oficios/lectura-oficios-config.model.ts
import { Observable } from 'rxjs';
import { FlowResult, TipoDocumento  } from '../../../features/services/lao/lectura-automatica-oficios.service';

export interface LecturaOficiosConfig {
  /** Título a mostrar en la card */
  title: string;

  /** Texto del botón principal */
  submitText?: string;

  /** Placeholder/label del datepicker */
  dateLabel?: string;

  tipoDocumento: TipoDocumento;

  /** Función que ejecuta el proceso (cada vista pasa su endpoint/servicio) */
  run: (rutaCarpeta: string, tipoDocumento: TipoDocumento) => Observable<FlowResult>;
}
