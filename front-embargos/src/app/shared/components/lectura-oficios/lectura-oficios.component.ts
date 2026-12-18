import { Component, Input, OnInit } from '@angular/core';
import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';
import { CommonModule } from '@angular/common';

import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatNativeDateModule } from '@angular/material/core';

import { FlowResult } from '../../../features/services/lao/lectura-automatica-oficios.service';
import { LecturaOficiosConfig } from './lectura-oficios-config.model';

@Component({
  selector: 'app-lectura-oficios',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatDatepickerModule,
    MatNativeDateModule,
    MatProgressBarModule
  ],
  templateUrl: './lectura-oficios.component.html'
})
export class LecturaOficiosComponent implements OnInit {

  @Input({ required: true }) config!: LecturaOficiosConfig;

  form!: FormGroup;

  totalOficios = 0;
  oficiosProcesados = 0;
  oficiosNoProcesados = 0;
  tiempoProceso = '0:00';

  cargando = false;
  errorMsg: string | null = null;

  constructor(private fb: FormBuilder) {}

  ngOnInit() {
    this.form = this.fb.group({
      fechaProceso: [null, Validators.required]
    });
  }

  onSubmit() {
    if (this.form.invalid || !this.config?.run) return;

    const fecha = this.form.value.fechaProceso as Date;
    const rutaCarpeta = this.formatDateYYYYMMDD(fecha);

    this.cargando = true;
    this.errorMsg = null;

    this.config.run(rutaCarpeta,this.config.tipoDocumento).subscribe({
      next: (res: FlowResult) => {
        this.totalOficios = res.totalOficios ?? 0;
        this.oficiosProcesados = res.oficiosProcesados ?? 0;
        this.oficiosNoProcesados = res.oficiosNoProcesados ?? 0;
        this.tiempoProceso = res.tiempoProceso ?? '0:00';
        this.cargando = false;
      },
      error: (err) => {
        // si usas interceptor puede venir string directamente
        this.errorMsg = err?.error?.message || err?.message || String(err) || 'Error al leer oficios';
        this.resetStats();
        this.cargando = false;
      }
    });
  }

  limpiarFormulario() {
    this.form.reset();
    this.resetStats();
    this.errorMsg = null;
  }

  get progreso(): number {
    const total = this.totalOficios || 0;
    return total === 0 ? 0 : Math.floor((this.oficiosProcesados / total) * 100);
  }

  private resetStats() {
    this.totalOficios = 0;
    this.oficiosProcesados = 0;
    this.oficiosNoProcesados = 0;
    this.tiempoProceso = '0:00';
  }

  private formatDateYYYYMMDD(d: Date): string {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }
}
