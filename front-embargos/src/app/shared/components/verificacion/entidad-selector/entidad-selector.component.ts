import { Component, Input, Output, EventEmitter, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatFormFieldModule } from '@angular/material/form-field';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { MatInputModule } from '@angular/material/input';
import { MatAutocompleteModule, MatAutocompleteTrigger } from '@angular/material/autocomplete';
import { debounceTime, map, Observable, startWith } from 'rxjs';

@Component({
  selector: 'app-entidad-selector',
  standalone: true,
  imports: [
    CommonModule,
    MatFormFieldModule,
    ReactiveFormsModule,
    MatInputModule,
    MatAutocompleteModule
  ],
  templateUrl: './entidad-selector.component.html',
  styleUrls: ['./entidad-selector.component.scss']
})
export class EntidadSelectorComponent {

  private _ente = ''; // valor actual
  private _prevEnte = '';
   
  @Input()
  set ente(val: string | undefined) {
    const nuevoValor = val || '';
   
    //Solo actualizamos si cambio realmente
    if(nuevoValor !== this._prevEnte){
      this._ente = nuevoValor;
      this._prevEnte = nuevoValor;
        //Siempre forzar actualizar el FormControl
      this.filtroControl.setValue(this._ente, { emitEvent: false });

      if(this._ente && !this._entes().includes(this._ente)){
        this.invalid.set(true);
      }else{
        this.invalid.set(false);
      }
    }
  }
  get value(): string {
    return this._ente;
  }

  //lista de los entes del padre
  @Input()
  set entes(val: string[]) {
    this._entes.set(val || []);
  }
   
  @Output() change = new EventEmitter<string>();

  filtroControl = new FormControl(''); // control del input para filtrar 
   _entes = signal<string[]>([]); // lista completa de entes
  invalid = signal(false);

  // Observable que filtra los entes en tiempo real
  entesFiltrados$: Observable<string[]> = this.filtroControl.valueChanges.pipe(
    startWith(this.value || ''),
    debounceTime(200),
    map(val => this._filter(val))
  );

  private _filter(value: string | null): string[] {
    const filterValue = (value || '').toLowerCase();
    return this._entes().filter(e => e.toLowerCase().includes(filterValue));
  }

  onSelection(value: string | null) {
    const v = value || '';
    this.invalid.set(false);
    this._prevEnte = v;
    this.change.emit(v);
  }

  onBlur(){
    const val= this.filtroControl.value || '';
    // const existe = this._entes().some(e => e.toLowerCase() === val.toLowerCase());
    //Se valida que existe en la lista entes
    if(!this._entes().includes(val)){
      this.invalid.set(true);
      this._prevEnte = '';
      this.filtroControl.setValue('',{emitEvent: false});
      this.change.emit('');
    }else{
      this.invalid.set(false);
      this._prevEnte=val;
      this.change.emit(val);
    }

  }

  validarYSeleccionar(event: any, trigger: MatAutocompleteTrigger) {
    const valorEscrito = this.filtroControl.value?.trim();
  
    // 1. Buscamos si el texto coincide exactamente con alguno de la lista (ignorando mayúsculas)
    const coincidencia = this._entes().find(
      e => e.toLowerCase() === valorEscrito?.toLowerCase()
    );
  
    if (coincidencia) {
      // 2. Si existe, actualizamos el control con el nombre exacto (por si escribió en minúsculas)
      this.filtroControl.setValue(coincidencia);
      
      // 3. Ejecutamos tu lógica de selección manual
      this.onSelection(coincidencia);
  
      // 4. Cerramos el panel del autocomplete para que no estorbe
      trigger.closePanel();
      
      // 5. Quitamos el foco si es necesario o prevenimos el comportamiento por defecto
      event.target.blur(); 
    } else {
      // Si no coincide, podrías marcarlo como inválido o limpiar el campo
      console.log("El ente ingresado no existe en la lista");
    }
  }
  
}
