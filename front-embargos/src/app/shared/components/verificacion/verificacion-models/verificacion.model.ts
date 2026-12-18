import { EstadoValidacionRepetidos } from '../verificacion-models/verificacion-enums';


export interface OficioInfo {
  embid: number | null;
  embIdLao?: number;
  //nombreArchivo: string;   // "...2255838_2.pdf"
  //totalPendientes: number; // "Faltan: 65"
  //hojaActual?: number;
  //totalHojas?: number;
  
  idEstEstado: number;
  embNumOficio: string;
  embFechaOficio: Date;
  embNumRadicado: string;
  embFechaCaptura: Date;
  embUsuarioCpatura: string;
  embRutaPdf: string;         // endpoint/URL segura al PDF
  embCtrlCoactivo: boolean;
  embCargoFuncionario: string;
  embNombreEnte: string;
  embCtrlFirma: boolean;
  codigoDepositoJudicial: string;
  embRutaOtros: string;
  embCiudad: string;
  embDepartamento: string;
  embDireccion:string;
  codigoInternoBanco: number;
  embEsDesembargo: boolean;
  embBancoDepositoJudicial: string;
  embConceptoEmbargo: string;
  embEsMasivo: boolean;
  embTipoMasivo: number;
  embLabel: string;
  embFisico: boolean;
  embAnomalia: boolean;
  embLabelCadena: string;
  embCtrlDirigido: boolean;
  embConceptoFamilia: string;
  embUsuarioComparaNombres: string;
  embFechaComparaNombres: string;
  generarCarta: boolean;
  embUsuarioCadena: string;
  embLimiteInembargabilidad: string;
  embFechaSello: Date;
  embCtrlResponsabilidadFiscal: boolean;
  embCeEsReiteracion: boolean;
  embRelacionLaboral: number;
  refDemandadoList: Demandado[]; 
  refDemandanteList: Demandante[];
  anomaliasEmbargoList: AnomaliaEmbargo[];
}

export interface Demandado {
  tiposIdDisponibles: string[]; 
  demId: number;
  demTipoId: string;  
  demNumId: string;
  demNombres: string;
  demSaldo: number;
  demCliente: boolean;
  demValorEmbargo: number;
  demNumDv: number;
  demNroProceso: string;
  demTipoCliente: number;
  demTipoEmbargo: number;
  demTipoRetencion: number;
  demXcom: boolean;
  demFechaHoraAfectacion: Date;
  demTipoAfectacion: string;
  demVerificadoMasivo: boolean;
  demFechaVerificadoMasivo: Date;
  demNombresApellidosBanco: string;
  demAnomalia: boolean;
  demNumeroEmbargo: number;
  demEspecialProcesado: boolean;
  demUsuarioCapturaEspecial: string;
  demFechaHoraCapturaEspecial: Date;
  demTextoCartaEspecial: string;
  demUsuarioAfectacion: string;
  demEsPrevioDesemb: boolean;
  demUsuarioNumEmbargo: string;
  demAnexosInembargables: boolean;
  demEnviadoOficinaEspecial: boolean;
  demInembargable: boolean;
  demPensionales: boolean;
  demJuridicoCuentaProcesado: boolean;
  demUsuarioJuridicoCuenta: string;
  verificadoClienteEspecial: boolean;
  textoVerificadoClienteEspecial: string;
  labelCartaEspecial: string;
  demRutaCartaEspecial: string;
  demUsuarioVerficiadoClienteEspecial: string;
  demFuncionarioBbva: boolean;
  demExcepInembargabilidad: boolean;
  demClienteEspecialXconn: boolean;
  refNroProceo1: string;
  refNroProceo2: string;
  refNroProceo3: string;
  procesado: boolean;
  demNotificacionOficinaObservacion: string;
  demAclararMonto: boolean;
  demHash: string;
  refCuentasDemandadoList: CuentaDemandado[];
  anomaliasDemandadoList: AnomaliaDemandado[];
}

export interface Demandante {
  tiposIdDisponibles: string[]; 
  demTipoId: string;  
  demNumId: string;
  demNombres: string;
}

export interface AnomaliaEmbargo{
  id: number;
  fechaGeneracion: Date;
  usuarioGeneracion: string;
  rutaSoporte: string;
  validada: boolean;
  fechaValidacion: Date;
  usuarioValidacion: Date;
}

export interface AnomaliaDemandado{
  d: number;
  fechaGeneracion: Date;
  usuarioGeneracion: string;
  rutaSoporte: string;
  consecutivoCarta: string;
  validada: boolean;
  fechaValidacion: Date;
  usuarioValidacion: Date;
}

export interface CuentaDemandado{
  cueId: number;
  cueNumCuenta: string;
  cueMonto: number;
  cueEstado: string;
  cueTipoCuent: number;
  cueFechaVencimiento: Date;
  cueValorCdt: number;
  cueComision: boolean;
  cueUsuarioIngresa: string;
  cueSaldo: number;
  pensional: boolean;
  inembargable: boolean;
  depositoElectronico: boolean;

}

export interface VerificacionState {
  
  embIdLao?: number;
  nombreArchivo: string;
  totalPendientes: number;
  embRutaPdf: string;
  
  embNumRadicado: string;                  
  label: string;                     
  radicadoIncompleto: boolean;       
  
  embNombreEnte: string;   
  embCiudad: string;
  embDepartamento: string;
  embDireccion:string;
  codigoInternoBanco: number;
  embCtrlCoactivo: boolean;

  demandados: Demandado[];           
  devolverEstado?: string;           
  observacion?: string;
}


export interface DevolverOficioRequestDTO {
  embIdLao: number;
  estado: string;
  observacion: string;
  pdfUrl: string;
}


export interface DemandadoDialogData {
  demandado?: Demandado;
  tiposIdDisponibles: string[];
  state: VerificacionState;
}

export interface EstadoValidacionDTO {

  codigo: number;
  mensaje: string;

}

export interface EmbargoRepetidoDTO {
  repetido: boolean;
  cantidadDemanadadosDiferente: boolean;
  ente?: string;
  numeroRadicado?: string;
  rutaPdf?: string;
  estadoValidacion: EstadoValidacionDTO;

}

export interface EmbargoValidarDTO {
  embIdLao: number | null;
  embNumRadicado: string;
  embNombreEnte: string;
  refDemandadoList: Demandado[];
}

export interface TiposIdentificacion {
  id: string;
  codigo: string;
  nombre: string;
}

export interface EnteJudicial {
  codigoInternoBanco: number;
  nombreEntidad: string;
  tipo: string;
  municipio: string;
  departamento: string;
  direccionDespacho: string;
  envioCorreo: boolean;
  correo: string;
  envioPlataforma: boolean;
  correoCe: string;
  CorreoReit: string;
}

