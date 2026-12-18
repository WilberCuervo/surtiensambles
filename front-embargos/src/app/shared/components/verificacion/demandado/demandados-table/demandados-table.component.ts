import { Component, Input, Output, EventEmitter,  OnChanges, SimpleChanges, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { MatTableModule } from '@angular/material/table';
import { MatTableDataSource } from '@angular/material/table';
import { Demandado, VerificacionState } from '../../verificacion-models/verificacion.model';
import { MatDialog } from '@angular/material/dialog';
import { DemandadoFormComponent } from '../demandado-form/demandado-form.component';
import { MessageDialogComponent } from '../../../message-dialog/message-dialog.component';
import { firstValueFrom } from 'rxjs';



@Component({
  selector: 'app-demandados-table',
  standalone: true,
  imports: [CommonModule, MatButtonModule, MatTableModule],
  templateUrl: './demandados-table.component.html',
  styleUrl: './demandados-table.component.scss'
})
export class DemandadosTableComponent implements OnChanges {
  
  @Input({ required: true }) state!: VerificacionState;
  
  @Input() demandados: Demandado[] = [];
  @Input() tiposIdDisponibles: string[] = [];
  @Output() add = new EventEmitter<Demandado>();
  @Output() edit = new EventEmitter<Demandado>();
  @Output() delete = new EventEmitter<Demandado>();


  displayedColumnsBase: string[] = ['tipo', 'id', 'nombre','valorEmbargo', 'acciones'];
  dataSource = new MatTableDataSource<Demandado>();
  displayedColumns: string[] = [];

  constructor(private dialog: MatDialog) {}

  ngOnChanges(changes: SimpleChanges) {    
    if (changes['demandados']) {
      this.dataSource.data = this.demandados || [];
    }
    if (changes['state']) {
      this.updateColumns();
    }
  }

  onAdd() {
  const dialogRef = this.dialog.open(DemandadoFormComponent, {
    width: '500px',
    data: {
      tiposIdDisponibles: this.tiposIdDisponibles,
      state: this.state
    }
  });

  dialogRef.afterClosed().subscribe(result => {
    if (result) {
      this.add.emit(result);
    }
  });
}


private updateColumns() {
  const agregar = this.state?.embCtrlCoactivo;

  if (!agregar) {
    this.displayedColumns = this.displayedColumnsBase;
    return;
  }

  const columns = [...this.displayedColumnsBase];
  const index = columns.indexOf('acciones');
  columns.splice(index, 0, 'numeroProces');
  this.displayedColumns = columns;
}



onEdit(d: Demandado) {
  const dialogRef = this.dialog.open(DemandadoFormComponent, {
    width: '500px',
    data: {
      demandado: d,
      state: this.state,
      tiposIdDisponibles: this.tiposIdDisponibles
    }
  });

  dialogRef.afterClosed().subscribe(result => {
    if (result) {
      this.edit.emit(result);
    }
  });
}



  onDelete(d: Demandado) {

  const dialogRef = this.dialog.open(MessageDialogComponent, {
    width: '400px',
    data: {
      title: 'Confirmar eliminación',
      message: `¿Desea eliminar a ${d.demNombres}?`,
      isError: true
    }
  });

  dialogRef.afterClosed().subscribe(() => {
    this.delete.emit(d);
  });
}



}