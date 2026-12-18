import { Component, Input, OnChanges } from '@angular/core';
import { CommonModule } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { NgxExtendedPdfViewerModule } from 'ngx-extended-pdf-viewer';
import { MatButton } from "@angular/material/button";
import { PdfViewerModule } from "ng2-pdf-viewer"



@Component({
  selector: 'app-pdf-viewer',
  standalone: true,
  imports: [CommonModule, NgxExtendedPdfViewerModule, MatButton, PdfViewerModule],
  templateUrl: './pdf-viewer.component.html',
  styleUrl: './pdf-viewer.component.scss'
})
export class PdfViewerComponent implements OnChanges{
  
  @Input() pdfPath?: string;           // Recibe la ruta real
  @Input() totalHojas = 0;
  @Input() hojaActual = 1;

  pdfUrl: string | null = null;

  constructor(private http: HttpClient) {}

  ngOnChanges() {
    if (!this.pdfPath) {
      this.pdfUrl = null;
      return;
    }
   // Obtener PDF como blob para no exponer la ruta
    this.http.get(this.pdfPath, { responseType: 'blob' }).subscribe(blob => {
      this.pdfUrl = URL.createObjectURL(blob);
      this.hojaActual = 1; // inicializamos en la primera página
    });
  }

  // Evento de ng2-pdf-viewer: cuando se carga el PDF
  afterLoadComplete(pdf: any) {
    this.totalHojas = pdf.numPages;
    console.log('Total de hojas:', this.totalHojas); 
    this.hojaActual = 1;
  }

    // Cambiar página
  cambiarPagina(delta: number) {
    let nuevaPagina = this.hojaActual + delta;
    if (nuevaPagina < 1) nuevaPagina = 1;
    if (nuevaPagina > this.totalHojas) nuevaPagina = this.totalHojas;
    this.hojaActual = nuevaPagina;
  }


}
