import { Component, computed, inject, signal, WritableSignal } from '@angular/core';
import { VerificacionComponent } from '../../../shared/components/verificacion/verificacion/verificacion.component';
import { VerificacionConfig } from '../../../shared/components/verificacion/verificacion-models/verificacion-config.model';
import { DevolverOficioRequestDTO, OficioInfo, VerificacionState, EmbargoRepetidoDTO, EmbargoValidarDTO, EnteJudicial } from '../../../shared/components/verificacion/verificacion-models/verificacion.model';
import { VerificacionLaoService } from '../../services/verificacion/verificacion-lao.service';
import { extraerLabelSegura, extraerNombreArchivoRegex } from '../../../utils/string-utils';
import { ObservationDialogComponent } from '../../../shared/components/dialog/observation-dialog/observation-dialog.component';
import { Demandado } from '../../../shared/components/verificacion/verificacion-models/verificacion.model';
import { MatDialog } from '@angular/material/dialog';
import { HttpClient } from '@angular/common/http';
import { ProcessLaoService } from '../../services/process/process-lao.service';
import { MessageDialogComponent } from '../../../shared/components/message-dialog/message-dialog.component';
import { catchError, forkJoin, Observable, switchMap, of } from 'rxjs';
import { finalize } from 'rxjs/operators';
import { ManagerService, } from '../../services/manager/manager.service';
import { EstadoValidacionRepetidos } from '../../../shared/components/verificacion/verificacion-models/verificacion-enums';

@Component({
  selector: 'app-verificacion-embargos',
  standalone: true,
  imports: [VerificacionComponent],
  templateUrl: './verificacion-embargos.component.html',
  styleUrl: './verificacion-embargos.component.scss'
})

export class VerificacionEmbargosComponent {


  private iniciarVerificacion = inject(VerificacionLaoService);
  private processLao = inject(ProcessLaoService);
  private managerSystem = inject(ManagerService);
  private dialog = inject(MatDialog);


  config: VerificacionConfig = {
    title: 'VERIFICACIÓN DE LAO - EMBARGOS',
    tipoDocumento: 'EMBARGO',
  };

state: WritableSignal<VerificacionState> = signal({
    embIdLao: 0,
    nombreArchivo: '',
    totalPendientes: 0,
    hojaActual: 1,
    totalHojas: 0,
    embRutaPdf: '',
    embNumRadicado: '',
    label: '',
    radicadoIncompleto: false,
    
    embNombreEnte: '',
    embCiudad: '',
    embDepartamento: '',
    embDireccion: '',
    codigoInternoBanco: 0,
    embCtrlCoactivo: false,

    demandados: [],
    devolverEstado: '',
    observacion: ''
});

  loading = signal(false);
  errorMsg= signal< string | null> (null);
  pdfPath:string = '';
  pdfUrl = '';

  procesos = signal<string[]>([]);
  entes= signal<string[]>([]); //Lista de entes Disponibles
  tiposIdentificacion = signal<string[]>([]);
  listaEntes: EnteJudicial[] = [];
 
  constructor(private processLaoService: ProcessLaoService,private http: HttpClient){}

  ngOnInit():void{
    debugger
    this.cargarEntes();
    this.cargarProceso();
    this.cargarTiposIdentificacion();
  }
  

  onIniciar(): void {
    debugger
  if (this.loading()) return; // Evita doble clic manual

  this.loading.set(true);
  this.iniciarVerificacion.iniciarVerificacion().subscribe({
    next: (datos) => {
      this.procesarDatosOficio(datos); // Pasa los datos reales, no el observable
      this.loading.set(false);
    },
    error: (err) => {
      console.error("Error en el servidor:", err);
      this.loading.set(false);
      // Aquí podrías mostrar un mensaje de error con un SnackBar
    }
  });
}

  onCambiarOficio():void {
    debugger
    if (this.loading()) return; // Evita doble clic manual

  this.loading.set(true);
  this.iniciarVerificacion.cambiarOficioVerificacion().subscribe({
    next: (datos) => {
      this.procesarDatosOficio(datos); // Pasa los datos reales, no el observable
      this.loading.set(false);
    },
    error: (err) => {
      this.loading.set(false);
      // Aquí podrías mostrar un mensaje de error con un SnackBar
    }
  });
  }

// Cambiamos el nombre de la variable de datos$ a datosOficio para ser claros: es un objeto, no un observable.
  procesarDatosOficio(datosOficio: OficioInfo) {
    this.loading.set(true);
    this.errorMsg.set(null);
    // Convertimos el objeto en un Observable para poder usar los operadores de RxJS
    of(datosOficio).pipe(
      switchMap(datos => {
        return forkJoin({
          pdfUrl: this.iniciarVerificacion.getPdf(datos.embRutaPdf).pipe(
            catchError(err => {
              console.error('Error al obtener PDF', err);
              return of(null);
            })
          ),
          faltantes: this.processLaoService.obtenerFaltantes().pipe(
            catchError(err => {
              console.error('Error al obtener faltantes', err);
              return of({ cantidad: 0 });
            })
          ),
          // Pasamos los datos originales al siguiente paso
          datosOriginales: of(datos)
          
        });
            
      })
      
    ).subscribe({
      next: ({ pdfUrl, faltantes, datosOriginales }) => {
        const nombreArchivo = extraerNombreArchivoRegex(datosOficio.embRutaOtros);
        const labelBackend = extraerLabelSegura(datosOriginales.embRutaPdf);
        const numRadicado = datosOriginales.embNumRadicado;


        console.log("Datos Originales", datosOriginales);
        this.pdfPath = datosOriginales.embRutaOtros;
        this.state.update(s => ({ 
          ...s,
          embNumRadicado: datosOriginales.embNumRadicado,
          label: labelBackend,
          radicadoIncompleto: false,
          embNombreEnte: datosOriginales.embNombreEnte,
         
            embIdLao: datosOriginales.embIdLao,
            nombreArchivo,          
            totalPendientes: faltantes.cantidad,
            embRutaPdf: pdfUrl ?? '',
         
          demandados: datosOriginales.refDemandadoList || [],
          devolverEstado: '',
          observacion: ''
        }));
      },
      error: (err) => {
        console.error("Error en el procesamiento:", err);
        this.errorMsg.set("Hubo un error al procesar los datos del oficio.");
        this.loading.set(false);
      },
      complete: () => {
        this.loading.set(false);
      }
    });
  }
  // Evento que recibe el estado desde app-devolver-estado
  onAceptarEstado(estadoSeleccionado: string) {

    const dialogRef = this.dialog.open(ObservationDialogComponent, {
      width: '400px',
      data: {
        embIdLao: this.state()?.embIdLao,
        estado: estadoSeleccionado,
        // fecha: new Date(),
        pdfUrl: this.pdfPath ,
        // usuario: this.state().oficio?.usuario
       
      }
    });

    dialogRef.afterClosed().subscribe(result => {
    console.log('Resultado del dialog:', result);
    if (!result || result.cancel || result.reset) {
      this.state.update(s => ({ ...s, devolverEstado: '' }));
      return;
    }

       // Validamos que venga la observación
      if (!result.observacion || result.observacion.trim() === '') {
        console.error('Observación vacía, no se enviará al backend');
        return;
      }

      // Construimos DTO
      const payload: DevolverOficioRequestDTO = {
        
      embIdLao: this.state()?.embIdLao || 0,
      estado: result.estado,
      observacion: result.observacion,
      pdfUrl: this.pdfPath || '',
     
      
    };


    // Actualizamos el state antes de enviar
    this.state.update(s => ({ ...s, estado: result.estado, observacion: result.observacion, pdfUrl: result.pdfUrl }));

    // Enviamos al backend
    this.processLao.devolverOficioPDF(payload).subscribe({
      next: res => {
        console.log('Enviado correctamente:', res);

//crear mensaje cuando res es ok

const dialogRef = this.dialog.open(MessageDialogComponent, {
    width: '500px',
    data: res
  });

  dialogRef.afterClosed().subscribe(() => {
    this.onIniciar();
  });

        // Limpiamos campos si quieres
        this.state.update(s => ({ ...s, devolverEstado: '', observacion: '' }));
      },
      error: err => {
        console.error('Error al enviar al backend:', err);
      }
      });
  });
  }

  enviarDevolverEstado(result: { estado: string; observation: string }) {
    // Construimos el DTO

    const payload: DevolverOficioRequestDTO = {
      embIdLao: this.state()?.embIdLao || 0, // agrega la propiedad id en state si no la tienes
      estado: result.estado,
      observacion: result.observation,
      pdfUrl: this.state()?.embRutaPdf || '',
      
      //usuario: 'usuarioActual', // reemplaza con tu contexto
      //fechaDevolucion: new Date().toISOString()
    };


    // Llamamos al backend
    this.processLao.devolverOficioPDF(payload).subscribe({

      next: (res) => {

        console.log('Devolución exitosa', res);
        // Aquí podrías mostrar snackbar o notificación al usuario
        this.state.update(s => ({
          ...s,
          devolverEstado: '', // reset si quieres limpiar
          observacion: ''
        }));
      },
      error: (err) => {
        console.error('Error al devolver oficio', err);
        // Mostrar mensaje de error al usuario
      }
    });
}


  onDevolverEstadoChange(valor: string) {
    this.state.update(s => ({
      ...s,
      devolverEstado: valor
    }));
  }

  onRadicadoChange(embNumRadicado: string) {
    this.state.update(s => ({
      ...s,
      embNumRadicado
    }));
    console.log("nuevo estado despues de cambiar el radicado", this.state());
  }

  onLabelChange(label: string) {
    this.state.update(s => ({ ...s, label }));
  }

  onRadicadoIncompletoChange(checked: boolean) {
    this.state.update(s => ({ ...s, radicadoIncompleto: checked }));
  }

  onEnteChange(embNombreEnte: string) {

  const enteSeleccionado = this.listaEntes.find(
    e => e.nombreEntidad === embNombreEnte
  );

  if (!enteSeleccionado) {
    console.warn('No se encontró el ente seleccionado');
    return;
  }

  this.state.update(s => ({
    ...s,
    embNombreEnte: enteSeleccionado.nombreEntidad,
    embCiudad: enteSeleccionado.municipio,
    embDepartamento: enteSeleccionado.departamento,
    embDireccion: enteSeleccionado.direccionDespacho,
    codigoInternoBanco: enteSeleccionado.codigoInternoBanco,
    embCtrlCoactivo: enteSeleccionado.tipo === 'COACTIVO' ? true : false,
  }));

}

onAddDemandado(d: Demandado) {
  // 1. Llamas a tu servicio
  this.iniciarVerificacion.validarCliente(d).subscribe({
    next: (datosActualizados) => {
      // 2. Actualizas el estado con lo que el back te devolvió
      this.state.update(s => ({
        ...s,
        demandados: [...(s.demandados || []), datosActualizados]
      }));
    },
    error: (err) => console.error('Error al guardar:', err)
  });
}

  
onEditDemandado(d: Demandado) {
  this.state.update(s => ({
    ...s,
    demandados: s.demandados.map(x =>
      x.demId=== d.demId ? d : x
    )
  }));
}


onDeleteDemandado(d: Demandado) {
  this.state.update(s => ({
    ...s,
    demandados: s.demandados.filter(x =>
      x.demNumId !== d.demNumId
    )
  }));
}

cargarEntes(){
  this.managerSystem.obtenerEntes().subscribe({
      next:(data) => {
      this.listaEntes = data; // guardas completo
      this.entes.set(data.map( i => i.nombreEntidad)); 
    },
    error:(err) =>{
      console.error('Error al cargar entes', err);
    }
  });
}

cargarProceso(){
  this.managerSystem.obtenerProceso().subscribe({
    next:(data) => {

        this.procesos.set(data.filter(p=> 
        p.toLowerCase() != this.config.tipoDocumento.toLowerCase()
      ));
    },
    error:(err) =>{
      console.error('Error al cargar los tipos de procesos', err);
    }
  });
}

cargarTiposIdentificacion(){
  this.managerSystem.obtenerTiposIdentificacion().subscribe( response => {
      const soloCodigos = response.map(item => item.codigo );
      this.tiposIdentificacion.set(soloCodigos);
      console.log("tiposIdentificacion() en el padre:", this.tiposIdentificacion());
  });
}


 onValidarDuplicados(): void {

    const s = this.state();

    const payload: EmbargoValidarDTO = {

      embIdLao: s.embIdLao ?? null,

      embNumRadicado: s.embNumRadicado?.trim() ?? '',

      embNombreEnte: s.embNombreEnte?.trim() ?? '',

      refDemandadoList: s.demandados ?? []

    };

    // Validación frontend
    const demandadosInvalidos = payload.refDemandadoList.some(d =>
      !d.demTipoId || !d.demNumId
    );

    if (demandadosInvalidos) {

      this.dialog.open(MessageDialogComponent, {
        width: '520px',
        panelClass: ['enterprise-dialog-panel'],
        data: {
          title: 'Demandados incompletos',
          message: 'Todos los demandados deben tener tipo y número de identificación'
        }
      });

      return;

    }


    this.loading.set(true);
    console.log(payload);

    this.iniciarVerificacion.validarDuplicados(payload)
      .pipe(
        finalize(() => this.loading.set(false))
      )
      .subscribe({

        next: (resp: EmbargoRepetidoDTO) => {

          this.manejarRespuestaDuplicado(resp);

        },

        error: (err) => {

          console.error('Error validarDuplicados', err);

          this.dialog.open(MessageDialogComponent, {
            width: '520px',
            panelClass: ['enterprise-dialog-panel'],
            data: {
              title: 'Error',
              message: 'Error validando duplicados en el servidor'
            }
          });

        }

      });

  }

  private manejarRespuestaDuplicado(resp: EmbargoRepetidoDTO) {
  console.log(resp);
  const validacionMensaje = this.validacionMensajes(resp);

  this.dialog.open(MessageDialogComponent, {
    width: '520px',
    panelClass: ['enterprise-dialog-panel'],
    data: {
      title: validacionMensaje.title,
      message: validacionMensaje.message
    }
  });

}

 private validacionMensajes(resp: EmbargoRepetidoDTO): { title: string, message: string } {

  const estado = resp.estadoValidacion;
  const codigo = estado.codigo;
  const mensaje = estado.mensaje;

  switch (codigo) {

    case EstadoValidacionRepetidos.EMBARGO_PROCESADO_REPETIDO:
      return {
        title: 'Embargo Repetido',
        message: mensaje
      };

    case EstadoValidacionRepetidos.EMBARGO_NO_COINCIDE_CANTIDAD_DEMANDADOS:
      return {
        title: 'Advertencia',
        message: `${mensaje} Ente: ${resp.ente} Radicado: ${resp.numeroRadicado}`
      };

    case EstadoValidacionRepetidos.EMBARGO_CONTINUAR_CAPTURA:
      return {
        title: 'Validación Exitosa',
        message: mensaje
      };

    default:
      return {
        title: 'Información',
        message: mensaje
      };

  }

}

}


