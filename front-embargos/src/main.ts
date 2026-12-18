import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { AppComponent } from './app/app.component';



// Importar pdfjs como módulo
import * as pdfjsLib from 'pdfjs-dist';

// Configurar worker para que Vite lo empaquete correctamente
(pdfjsLib as any).GlobalWorkerOptions.workerSrc = new URL(
  'pdfjs-dist/build/pdf.worker.min.js',
  import.meta.url
).toString();

bootstrapApplication(AppComponent, appConfig)
  .catch((err) => console.error(err));