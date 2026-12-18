import { Component, inject } from '@angular/core';
import { ViewChild } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { CommonModule } from '@angular/common';

import { FormBuilder, FormGroup, Validators, ReactiveFormsModule } from '@angular/forms';


import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import {MatLuxonDateModule} from '@angular/material-luxon-adapter';




import { FileUploaderComponent } from '../../../shared/components/file-uploader/file-uploader.component';
import { FileUploaderConfig } from '../../../shared/components/file-uploader/file-uploader-config.model';
import { UploadOficiosService } from '../../services/ca/upload-oficios.service';
import { TipoDocumento } from '../../services/lao/lectura-automatica-oficios.service';
import { MessageDialogComponent } from '../../../shared/components/message-dialog/message-dialog.component';
import { ErrorHandlerService }  from '../../../core/services/error-handler.service';


@Component({
  selector: 'app-cargue-oficios',
  standalone:true,

  
  imports: [CommonModule,
    ReactiveFormsModule,
    MatCardModule,
    MatFormFieldModule,
    MatInputModule,
    MatButtonModule,
    MatDatepickerModule,
    MatLuxonDateModule,
    FileUploaderComponent
  ],
  templateUrl: './cargue-oficios.component.html',
  styleUrl: './cargue-oficios.component.scss'
})
export class CargueOficiosComponent {
  private uploadSvc = inject(UploadOficiosService);
  private fb = inject(FormBuilder);
  private dialog = inject(MatDialog);

  private errorHandler = inject(ErrorHandlerService);

  @ViewChild(FileUploaderComponent) uploader!: FileUploaderComponent;

  form: FormGroup = this.fb.group({
    fechaProceso: [ null, Validators.required]
  });

  files: File[] = [];
  errors: any[] = [];
  cargando = false;
  msg: string | null = null;

  tipoDocumento: TipoDocumento = 'EMBARGO';

  uploaderConfig: FileUploaderConfig = {
    title: 'Subir oficios (PDF)',
    accept: 'application/pdf,.pdf',
    allowedExtensions: ['pdf'],
    maxFileSizeMB: 25,
    multiple: true,
    required: true,
    hint: 'Seleccione uno o varios archivos PDF para cargarlos al sistema.',
    buttonText: 'Seleccionar PDFs'
  };
  
 limpiarTodo() {
    this.form.reset({
      fechaProceso: null//new Date() 
    });

    this.files = [];
    this.errors = [];
    this.msg = null;
    this.cargando = false;

    // limpia el componente hijo (uploader)
    this.uploader?.reset();
  }

  LimpiarFecha(){
     this.form.reset({
      fechaProceso: null 
    });
  }

  private toJSDate(value: any): Date {
  if (!value) return new Date(NaN);
  if (typeof value?.toJSDate === 'function') return value.toJSDate(); 
  if (value instanceof Date) return value;
  return new Date(value);
}


  onFechaChange(value: any) {
  this.form.get('fechaProceso')?.setValue(value);
}



  subir() {

    if (this.form.get('fechaProceso')?.invalid) {

    this.dialog.open(MessageDialogComponent, {
      width: '520px',
      panelClass: ['enterprise-dialog-panel'],
      data: {
        title: 'Cargue de Oficios',
        message: 'Debe seleccionar la fecha del proceso antes de cargar los archivos.',
        isError: true
      }
    });

    return;
  }

    if (this.form.invalid || this.files.length === 0 || this.errors.length > 0) return;

    //const fecha = this.form.value.fechaProceso as Date;
    const raw = this.form.value.fechaProceso;
    const fecha = this.toJSDate(raw);

    const carpetaDelDia = this.formatDateYYYYMMDD(fecha);

    this.cargando = true;
    

     this.uploadSvc.uploadSavePdfs(this.files, carpetaDelDia).subscribe({
      next: (rutas) => {        
        this.cargando = false;
        const messages = `Archivos guardados correctamente.\nGuardados: ${rutas.length}`;
        const ref = this.dialog.open(MessageDialogComponent, {
           width: '520px',
          panelClass: ['enterprise-dialog-panel'], // aplica los estilos
          data: {
            title: 'Cargue de Oficios',
            message: messages,            
            isError: false
          }

        });

        // al cerrar el modal, limpiamos todo
        ref.afterClosed().subscribe(() => this.limpiarTodo());

      },
      error: (err) => {        
        this.cargando = false;

  this.errorHandler.handle(err, {
    title: 'Cargue de Oficios',

    afterClose: (status) => {
      // Lógica específica de este módulo
      
      if (status === 401) {
        this.limpiarTodo();
      } else {
        this.files = [];
        this.uploader?.reset();
      }
    }
  });



      }


    });
  }


  onFiles(files: File[]) {
    this.files = files;
    // aquí luego haces el POST multipart
  }

  onErrors(errs: any) {
    // opcional: log o mostrar algo adicional
  }

   private formatDateYYYYMMDD(d: Date): string {
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, '0');
    const day = String(d.getDate()).padStart(2, '0');
    return `${y}-${m}-${day}`;
  }

}
