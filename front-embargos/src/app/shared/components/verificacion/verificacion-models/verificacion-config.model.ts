import { TipoDocumento } from '../../../../features/services/lao/lectura-automatica-oficios.service';

export interface VerificacionConfig {
  title: string;
  tipoDocumento: TipoDocumento;

  // textos opcionales por módulo
  iniciarText?: string;         // "Iniciar"
  cambiarOficioText?: string;   // "Cambiar Oficio"
  aceptarText?: string;         // "Aceptar"
}
