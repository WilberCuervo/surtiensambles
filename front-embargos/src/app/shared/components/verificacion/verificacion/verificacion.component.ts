import { Component, Input, Output, EventEmitter, SimpleChanges, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';

import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { VerificacionConfig } from '../verificacion-models/verificacion-config.model';
import { VerificacionState, Demandado, OficioInfo, DevolverOficioRequestDTO } from '../verificacion-models/verificacion.model';
import { MatDividerModule } from '@angular/material/divider';
import { PdfViewerComponent } from '../pdf-viewer/pdf-viewer.component';
import { DevolverEstadoComponent } from '../devolver-estado/devolver-estado.component';
import { RadicadoFormComponent } from '../radicado-form/radicado-form.component';
import { EntidadSelectorComponent } from '../entidad-selector/entidad-selector.component';
import { DemandadosTableComponent } from '../demandado/demandados-table/demandados-table.component';

@Component({
  selector: 'app-verificacion-component',
  imports: [
    CommonModule,
    MatButtonModule,
    MatCardModule,
    PdfViewerComponent,
    DevolverEstadoComponent,
    RadicadoFormComponent,
    EntidadSelectorComponent,
    DemandadosTableComponent,
    MatDividerModule
  ],
  templateUrl: './verificacion.component.html',
  styleUrl: './verificacion.component.scss'
})

export class VerificacionComponent {



  @Input({ required: true }) config!: VerificacionConfig;
  @Input({ required: true }) state!: VerificacionState;

  @Input() devolverEstado!: DevolverOficioRequestDTO;

  @Input() procesosDisponibles: string[] = [];   // para dropdown "Devolver estado"
  @Input() entesDisponibles: string[] = [];     // para combo "Ente"
  @Input() tiposIdDisponibles: string[] = []; // Aqui se recibe el array de codigos de id


  @Input() loading = false;
  @Input() errorMsg: string | null = null;

  @Output() iniciar = new EventEmitter<void>();
  @Output() cambiarOficio = new EventEmitter<void>();
  @Output() aceptarDevolverEstado = new EventEmitter<string>();
  @Output() devolverEstadoChange= new EventEmitter<string>();

  @Output() radicadoChange = new EventEmitter<string>();
  @Output() labelChange = new EventEmitter<string>();
  @Output() radicadoIncompletoChange = new EventEmitter<boolean>();
  @Output() enteChange = new EventEmitter<string>();

  @Output() addDemandado = new EventEmitter<Demandado>();
  @Output() editDemandado = new EventEmitter<Demandado>();
  @Output() deleteDemandado = new EventEmitter<Demandado>();

  @Output() validarDuplicados = new EventEmitter<void>();


  ngOnInit() {
    console.log("tiposIdDisponibles en ngOnInit:", this.tiposIdDisponibles);
  }
   onIniciar(): void {
    this.iniciar.emit();
  }

  onCambiarOficio(): void {
    this.cambiarOficio.emit();
  }

  onRadicadoChange(value: string) {
    this.radicadoChange.emit(value);
  }

  onLabelChange(value: string) {
    this.labelChange.emit(value);
  }

  onRadicadoIncompletoChange(checked: boolean) {
    this.radicadoIncompletoChange.emit(checked);
  }

  onEnteChange(value: string) {
    //Emitimos al Padre
    this.enteChange.emit(value);
  }

  onDevolverEstadoChange(value: string){
    this.devolverEstadoChange.emit(value);
  }

  onValidarDuplicados() {
    this.validarDuplicados.emit();
  }

  ngOnChanges(changes: SimpleChanges) {
    if (changes['tiposIdDisponibles']) {
      if (this.tiposIdDisponibles && this.tiposIdDisponibles.length > 0) {
        console.log("tiposIdDisponibles en hijo intermedio:", this.tiposIdDisponibles);
      } else {
        console.log("tiposIdDisponibles está vacío o indefinido.");
      }
    }
}

}


