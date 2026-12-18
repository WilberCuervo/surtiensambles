import { Component, Inject, Input, SimpleChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatButtonModule } from '@angular/material/button';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Demandado, DemandadoDialogData, VerificacionState } from '../../verificacion-models/verificacion.model';

@Component({
  selector: 'app-demandado-form',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatDialogModule,
    MatButtonModule,
    MatInputModule,
    MatSelectModule
  ],
  templateUrl: './demandado-form.component.html',
  styleUrls: ['./demandado-form.component.scss']
})
export class DemandadoFormComponent {

  tiposIdDisponibles: string[] = [];
  form: FormGroup;
  isEdit = false;
  state!: VerificacionState;

  constructor(
  private fb: FormBuilder,
  private dialogRef: MatDialogRef<DemandadoFormComponent>,
  @Inject(MAT_DIALOG_DATA) public data: DemandadoDialogData
) {

  const demandado = data?.demandado;
  this.state = data?.state; 

  console.log("Este es el dato: ******* ", this.state);

  this.isEdit = !!demandado;
  this.tiposIdDisponibles = data?.tiposIdDisponibles ?? [];

  this.form = this.fb.group({
    demTipoId: [demandado?.demTipoId || 'CC', Validators.required],
    demNumId: [demandado?.demNumId || '', Validators.required],
    demNombres: [demandado?.demNombres || '', Validators.required],
    demValorEmbargo: [demandado?.demValorEmbargo || 0, [Validators.required, Validators.min(0)]],
  });

  this.form.get('demNombres')?.valueChanges.subscribe(value => {
  if (value) {
    this.form.get('demNombres')?.setValue(value.toUpperCase(), {
      emitEvent: false
    });
  }
});

  // AQUÍ agregas el campor NroProceso dinamicamente
  if (this.state?.embCtrlCoactivo) {
    console.log("Es coactivo:", this.state.embCtrlCoactivo);
    this.form.addControl(
      'demNroProceso',
      this.fb.control(demandado?.demNroProceso || '', Validators.required)
    );
  }
}

  guardar() {
    const molde: Demandado = {
      tiposIdDisponibles: [],
      demId: 0,
      demTipoId: '',  
      demNumId: '',
      demNombres: '',
      demSaldo: 0,
      demCliente: false,
      demValorEmbargo: 0,
      demNumDv: 0,
      demNroProceso: '',
      demTipoCliente: 0,
      demTipoEmbargo: 0,
      demTipoRetencion: 0,
      demXcom: false,
      demFechaHoraAfectacion: new Date,
      demTipoAfectacion: '',
      demVerificadoMasivo: false,
      demFechaVerificadoMasivo: new Date,
      demNombresApellidosBanco: '',
      demAnomalia: false,
      demNumeroEmbargo: 0,
      demEspecialProcesado: false,
      demUsuarioCapturaEspecial: '',
      demFechaHoraCapturaEspecial: new Date,
      demTextoCartaEspecial: '',
      demUsuarioAfectacion: '',
      demEsPrevioDesemb: false,
      demUsuarioNumEmbargo: '',
      demAnexosInembargables: false,
      demEnviadoOficinaEspecial: false,
      demInembargable: false,
      demPensionales: false,
      demJuridicoCuentaProcesado: false,
      demUsuarioJuridicoCuenta: '',
      verificadoClienteEspecial: false,
      textoVerificadoClienteEspecial: '',
      labelCartaEspecial: '',
      demRutaCartaEspecial: '',
      demUsuarioVerficiadoClienteEspecial: '',
      demFuncionarioBbva: false,
      demExcepInembargabilidad: false,
      demClienteEspecialXconn: false,
      refNroProceo1: '',
      refNroProceo2: '',
      refNroProceo3: '',
      procesado: false,
      demNotificacionOficinaObservacion: '',
      demAclararMonto: false,
      demHash: '  ',
      refCuentasDemandadoList: [],
      anomaliasDemandadoList: [],
    };
    if (this.form.valid) {
      const updated = {
      ...molde,
      ...this.data?.demandado, // conserva propiedades originales
      ...this.form.value       // sobreescribe con lo editado
    };

    this.dialogRef.close(updated);

    }
  }

  cancelar() {
    this.dialogRef.close();
  }

  ngOnChanges() {
    this.updateNumeroProcesoValidator();
  }

private updateNumeroProcesoValidator() {
  const control = this.form.get('demNroProceso');

  if (this.state?.embCtrlCoactivo) {
    control?.setValidators([Validators.required]);
  } else {
    control?.clearValidators();
    control?.setValue(null); // opcional: limpiar valor
  }

  control?.updateValueAndValidity();
}

}