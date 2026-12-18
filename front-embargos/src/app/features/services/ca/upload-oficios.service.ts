import { Injectable } from '@angular/core';
import { HttpClient, HttpParams, HttpEvent } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse } from '../../../core/models/api-response';
import { TipoDocumento } from '../lao/lectura-automatica-oficios.service';

@Injectable({
  providedIn: 'root'
})
export class UploadOficiosService {
  private baseUrl = `${environment.gatewayBaseUrl}${environment.apiPrefix}${environment.flowDocumentsEndpoint}`;

   constructor(private http: HttpClient) {}

    uploadSavePdfs(files: File[],carpetaDia :string): Observable<string[]> {
    const formData = new FormData();

    // IMPORTANTE: el backend espera @RequestPart("file")
    // Para lista, repites el mismo key "file" por cada archivo
    
    files.forEach(f => {formData.append('file', f, f.name)});
    //const params = new HttpParams().set('carpetaDelDia',carpetaDia);
    formData.append('carpetaDelDia', carpetaDia);

    return this.http
    .post<ApiResponse<string[]>>(
      `${this.baseUrl}/uploadSavePdfs`,
      formData
    )
    .pipe(
      map(res => {
        
        if (!res.success) {
          throw new Error(res.message || 'No fue posible guardar los archivos');
        }
        return res.data ?? [];
      })
    );
}

  /*uploadPdf(files: File[], tipoDocumento: TipoDocumento, rutaCarpeta?: string): Observable<ApiResponse<string[]>> {
    const formData = new FormData();
    files.forEach(f => formData.append('files', f));

    let params = new HttpParams().set('tipoDocumento', tipoDocumento);
    if (rutaCarpeta) params = params.set('rutaCarpeta', rutaCarpeta);

    return this.http.post<ApiResponse<string[]>>(`${this.baseUrl}/upload`, formData, { params });
  }*/

  // Si quieres progreso (opcional)
  uploadPdfWithProgress(files: File[], tipoDocumento: TipoDocumento, rutaCarpeta?: string): Observable<HttpEvent<ApiResponse<string[]>>> {
    const formData = new FormData();
    files.forEach(f => formData.append('files', f));

    let params = new HttpParams().set('tipoDocumento', tipoDocumento);
    if (rutaCarpeta) params = params.set('rutaCarpeta', rutaCarpeta);

    return this.http.post<ApiResponse<string[]>>(`${this.baseUrl}/upload`, formData, {
      params,
      reportProgress: true,
      observe: 'events'
    });
  }
}
