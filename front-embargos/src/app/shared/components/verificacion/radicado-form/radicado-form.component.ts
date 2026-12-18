import { Component, Input, Output, EventEmitter, OnInit, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { FormControl, FormsModule, Validators, ReactiveFormsModule } from '@angular/forms';

@Component({
  selector: 'app-radicado-form',
  standalone: true,
  imports: [CommonModule, MatFormFieldModule, MatInputModule, MatCheckboxModule, FormsModule, ReactiveFormsModule],
  templateUrl: './radicado-form.component.html',
  styleUrl: './radicado-form.component.scss'
})
export class RadicadoFormComponent implements OnInit {

  // Inputs que vienen del padre
  private _radicado = '';
  @Input()
  set radicado(value: string) {
    this._radicado = value || '';
    this.radicadoControl?.setValue(this._radicado, { emitEvent: false }); 
  }
  get radicado():string {
     return this._radicado; 
  }

  @Input() radicadoIncompleto = false;

  private _label = '';
  @Input()
  set label(value: string) {
    this._label = value || '';
  }
  get label() { return this._label; }

  // Outputs para emitir cambios al padre
  @Output() radicadoChange = new EventEmitter<string>();
  @Output() labelChange = new EventEmitter<string>();
  @Output() radicadoIncompletoChange = new EventEmitter<boolean>();

  // FormControl para el input
  radicadoControl!: FormControl;

  // Errores de validación
  requiredError = signal(false);
  patternError = signal(false);

  ngOnInit(): void {
    this.radicadoControl = new FormControl('', [
      Validators.required,
      Validators.pattern(/^\d{0,23}$/)
    ]);

    // Suscripción a cambios del usuario
    this.radicadoControl.valueChanges.subscribe(val => {
      if (val === null) {
        this.radicadoChange.emit('');
        this.requiredError.set(true);
        this.patternError.set(true);
        return;
      }

      // Limpiar cualquier carácter que no sea número
      const limpio = val.replace(/\D/g, '').slice(0, 23);

      // Actualizamos control si se modificó
      if (limpio !== val) {
        this.radicadoControl.setValue(limpio, { emitEvent: false });
      }

      this.radicadoChange.emit(limpio);
      this.requiredError.set(!limpio);
      this.patternError.set(!/^\d{0,23}$/.test(limpio));
    });
  }

  // Evita escribir letras o caracteres especiales
  onKeyPress(event: KeyboardEvent) {
    if (!/[0-9]/.test(event.key)) {
      event.preventDefault();
    }
  }

  // Bloquea pegar
  onPaste(event: ClipboardEvent) {
    const pasted = event.clipboardData?.getData('text') || '';
    if (!/^\d{0,23}$/.test(pasted)) {
      event.preventDefault();
    }
  }

  // Bloquea arrastrar y soltar
  onDrop(event: DragEvent) {
    event.preventDefault();
  }

}
