import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { ApiResponse } from '../../../core/models/api-response';

export interface FlowResult {
  totalOficios?: number;
  oficiosProcesados?: number;
  oficiosNoProcesados?: number;
  tiempoProceso?: string;
}

export type TipoDocumento = 'EMBARGO' | 'DESEMBARGO' | 'REITERACIONES' | 'TRASLADO';

@Injectable({ providedIn: 'root' })
export class LecturaManualOficiosService {
  
  private baseUrl = `${environment.gatewayBaseUrl}${environment.apiPrefix}${environment.flowDocumentsEndpoint}`;

  constructor(private http: HttpClient) {}

 /* flowProcess(rutaCarpeta: string): Observable<FlowResult> {
    const params = new HttpParams().set('rutaCarpeta', rutaCarpeta);
    return this.http.post<FlowResult>(`${this.baseUrl}/flowDocument`, null, { params });
  }*/

    flowProcess(rutaCarpeta: string, tipoDocumento: string): Observable<FlowResult> {
      const params = new HttpParams()
      .set('rutaCarpeta', rutaCarpeta)
      .set('tipoDocumento',tipoDocumento);
    return this.http
      .post<ApiResponse<FlowResult>>(`${this.baseUrl}/flowDocument`,null, {
        params
      })
      .pipe(
        map(res => {
          if (!res.success) {
            throw new Error(res.message || 'Proceso fallido');
          }
          return res.data ?? {};
        })
      );
  }
}
