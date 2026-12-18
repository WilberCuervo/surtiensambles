import { Component, Input, Output, EventEmitter, CUSTOM_ELEMENTS_SCHEMA } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { MatButtonModule } from '@angular/material/button';

@Component({
  selector: 'app-devolver-estado',
  standalone: true,
  imports: [CommonModule, MatFormFieldModule, MatSelectModule, MatButtonModule],
  templateUrl: './devolver-estado.component.html',
  styleUrl: './devolver-estado.component.scss'
})
export class DevolverEstadoComponent { //implements OnChanges 
  @Input() procesos: string[] = [];
  @Input() value: string = '';
  @Input() aceptarText = 'Aceptar';

  @Output() valueChange = new EventEmitter<string>();
  @Output() accept = new EventEmitter<string>();

  onSelectChange(valor: string) {
    this.valueChange.emit(valor);
  }

}
