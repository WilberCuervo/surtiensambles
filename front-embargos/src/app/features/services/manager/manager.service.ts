import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { environment } from '../../../../environments/environment.production';
import { ApiResponse } from '../../../core/models/api-response';
import { map } from 'rxjs';
import { EnteJudicial, TiposIdentificacion } from '../../../shared/components/verificacion/verificacion-models/verificacion.model';

@Injectable({
  providedIn: 'root'
})
export class ManagerService {

  private baseUrl = `${environment.gatewayBaseUrl}${environment.apiPrefix}`;
  


  constructor(private http: HttpClient) { }

  obtenerProceso(){
    return this.http.get<ApiResponse<string[]>>(`${this.baseUrl}${environment.catalogosTipoProcesoEndpoint}`).pipe(
          map(resp => resp.data));
  }

  obtenerTiposIdentificacion(){
    return this.http.get<TiposIdentificacion[]>(`${this.baseUrl}${environment.catalogosEmbargosEndPoint}/tipos-identificacion`).pipe(
       map(resp => resp));
  }

  obtenerEntes(){
    return this.http.get<ApiResponse<EnteJudicial[]>>(`${this.baseUrl}${environment.catalogosEmbargosEndPoint}/entes-judiciales`).pipe(
      map(resp => resp.data));
  }
}
