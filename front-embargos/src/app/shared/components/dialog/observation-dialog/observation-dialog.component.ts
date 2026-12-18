import { Component, Inject } from '@angular/core';
import { FormsModule } from '@angular/forms'; 
import { MAT_DIALOG_DATA, MatDialogRef, MatDialogTitle, MatDialogContent, MatDialogActions, MatDialog } from '@angular/material/dialog';
import { MatFormField, MatLabel } from "@angular/material/form-field";
import { MatInput } from "@angular/material/input";
import { InfoDialogComponent } from '../info-dialog/info-dialog.component';
import { MatButtonModule } from '@angular/material/button';

@Component({
  selector: 'app-observation-dialog',
  imports: [FormsModule, MatDialogTitle, MatDialogContent,MatButtonModule, MatFormField, MatLabel, MatInput, MatDialogActions],
  templateUrl: './observation-dialog.component.html',
  styleUrl: './observation-dialog.component.scss'
})
export class ObservationDialogComponent {

  observacion: string='';

  constructor(
    public dialogRef: MatDialogRef<ObservationDialogComponent>,
    @Inject(MAT_DIALOG_DATA) public data:any,
    public dialogInf: MatDialog
  ){}


  enviar(){
  if(!this.observacion || this.observacion.trim() === ''){
    // Abrimos un diálogo informativo
      this.dialogInf.open(InfoDialogComponent, {
        width: '300px',
        data: { message: 'Debe escribir una observación antes de enviar.' }
      });
      return; 
    }
    this.dialogRef.close({...this.data, observacion: this.observacion});
  }

  cerrar() {
  // Si no escribió observación → enviamos reset
  if (!this.observacion || this.observacion.trim() === '') {
    this.dialogRef.close({ reset: true });
  } else {
    this.dialogRef.close({ cancel: true});
  }
}


}
