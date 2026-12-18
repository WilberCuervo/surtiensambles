import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { environment } from '../../../../environments/environment.production';
import { DevolverOficioRequestDTO, OficioInfo } from '../../../shared/components/verificacion/verificacion-models/verificacion.model';
import { map, Observable } from 'rxjs';
import { ApiResponse } from '../../../core/models/api-response';

export interface FaltantesDTO {
  cantidad: number;
  fechaHoraProceso: string;
}

@Injectable({
  providedIn: 'root'
})
export class ProcessLaoService {
  
  pdfUrl: string | null = null;
  pdfBlob: Blob | null = null;
  private baseUrl = `${environment.gatewayBaseUrl}${environment.apiPrefix}${environment.processEmbargosEndpoint}`;

  constructor(private http: HttpClient) { }
 
  obtenerFaltantes(){
    return this.http.get<ApiResponse<FaltantesDTO>>(`${this.baseUrl}/cantidad-oficios-faltantes`).pipe(
      map(res => {
        if (!res.success) {
          throw new Error(res.message || 'No fue posible guardar los archivos');
        }
        return res.data ?? [];
      })
    );
  }

  devolverOficioPDF(request: DevolverOficioRequestDTO): Observable<any>{
    return this.http.post<any>(`${this.baseUrl}/devolver-oficio`,request)
    .pipe(map(resp =>{
    return resp.data? resp.data: resp }));
  }

  iniciarVerificacion(): Observable<OficioInfo>{
    return this.http.get<any>(
      `${this.baseUrl}/iniciar`)
      .pipe(map(resp => {
        return resp.data? resp.data: resp;
    }));
  }
  
  cambiarOficioVerificacion(): Observable<OficioInfo>{
    return this.http.get<any>(
      `${this.baseUrl}/cambiar-oficio`)
      .pipe(map(resp => {
      return resp.data? resp.data: resp;
    }));
  }

}
