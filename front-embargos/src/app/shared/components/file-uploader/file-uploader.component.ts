import { Component, EventEmitter, Input, Output } from '@angular/core';
import { CommonModule } from '@angular/common';
import { MatCardModule } from '@angular/material/card';
import { MatButtonModule } from '@angular/material/button';

import { FileUploaderConfig } from './file-uploader-config.model';

type ValidationErrorCode = 'EXTENSION' | 'SIZE' | 'REQUIRED';

export interface FileValidationError {
  code: ValidationErrorCode;
  fileName?: string;
  message: string;
}

@Component({
  selector: 'app-file-uploader',
  standalone: true,
  imports: [CommonModule, MatCardModule, MatButtonModule],
  templateUrl: './file-uploader.component.html',
  styleUrl: './file-uploader.component.scss'
})
export class FileUploaderComponent {

    @Input() config: FileUploaderConfig = {
    title: 'Subir archivos',
    accept: '',
    allowedExtensions: [],
    maxFileSizeMB: 25,
    multiple: true,
    required: false,
    hint: '',
    buttonText: 'Seleccionar archivos'
  };

  @Input() disabled = false;


  @Output() filesChange = new EventEmitter<File[]>();           // entrega archivos válidos
  @Output() validationErrors = new EventEmitter<FileValidationError[]>(); // entrega errores


  selectedFiles: File[] = [];
  errors: FileValidationError[] = [];

  onPickFiles(input: HTMLInputElement) {
    if (this.disabled) return;
    input.click();
  }

  public reset(): void {
    this.clear();
  }

  onFilesSelected(event: Event) {
    const input = event.target as HTMLInputElement;
    const list = input.files ? Array.from(input.files) : [];

    // reset
    this.errors = [];
    const valid: File[] = [];

    for (const f of list) {
      const ext = this.getExtension(f.name);
      const maxBytes = (this.config.maxFileSizeMB ?? 25) * 1024 * 1024;

      // validar extensión
      if (this.config.allowedExtensions?.length) {
        const allowed = this.config.allowedExtensions.map(x => x.toLowerCase());
        if (!ext || !allowed.includes(ext)) {
          this.errors.push({
            code: 'EXTENSION',
            fileName: f.name,
            message: `Archivo no permitido: ${f.name}. Extensiones válidas: ${allowed.join(', ')}`
          });
          continue;
        }
      }

      // validar tamaño
      if (f.size > maxBytes) {
        this.errors.push({
          code: 'SIZE',
          fileName: f.name,
          message: `Archivo muy grande: ${f.name}. Máximo ${(this.config.maxFileSizeMB ?? 25)} MB`
        });
        continue;
      }

      valid.push(f);
    }

    // si required y no hay válidos
    if (this.config.required && valid.length === 0) {
      this.errors.push({
        code: 'REQUIRED',
        message: 'Debes seleccionar al menos un archivo válido.'
      });
    }

    // aplica multiple
    this.selectedFiles = (this.config.multiple ?? true) ? valid : valid.slice(0, 1);

    // emitir
    this.filesChange.emit(this.selectedFiles);
    this.validationErrors.emit(this.errors);

    // permite volver a seleccionar el mismo archivo
    input.value = '';
  }

  removeFile(i: number) {
    this.selectedFiles.splice(i, 1);
    this.selectedFiles = [...this.selectedFiles];
    this.filesChange.emit(this.selectedFiles);

    if (this.config.required && this.selectedFiles.length === 0) {
      this.errors = [{ code: 'REQUIRED', message: 'Debes seleccionar al menos un archivo válido.' }];
      this.validationErrors.emit(this.errors);
    }
  }

  clear() {
    this.selectedFiles = [];
    this.errors = [];
    this.filesChange.emit([]);
    this.validationErrors.emit([]);
  }

  private getExtension(name: string): string {
    const idx = name.lastIndexOf('.');
    return idx >= 0 ? name.substring(idx + 1).toLowerCase() : '';
  }


}
