import { Injectable, Resource } from "@angular/core";
import { environment } from "../../../../environments/environment";
import { HttpClient } from "@angular/common/http";
import { map, Observable } from "rxjs";
import {
  DevolverOficioRequestDTO,
  OficioInfo,
  EmbargoValidarDTO,
  EmbargoRepetidoDTO,
  Demandado,
} from "../../../shared/components/verificacion/verificacion-models/verificacion.model";
import { ApiResponse } from "../../../core/models/api-response";

@Injectable({
  providedIn: "root",
})
export class VerificacionLaoService {
  pdfUrl: string | null = null;
  pdfBlob: Blob | null = null;
  private baseUrl = `${environment.gatewayBaseUrl}${environment.apiPrefix}${environment.validationEmbargosEndpoint}`;

  constructor(private http: HttpClient) {}

  iniciarVerificacion(): Observable<OficioInfo> {
    return this.http.get<any>(`${this.baseUrl}/iniciar-verificacion`).pipe(
      map((resp) => {
        return resp.data ? resp.data : resp;
      }),
    );
  }

  cambiarOficioVerificacion(): Observable<OficioInfo> {
    return this.http.get<any>(`${this.baseUrl}/cambiar-oficio`).pipe(
      map((resp) => {
        return resp.data ? resp.data : resp;
      }),
    );
  }

  getPdf(ruta: string) {
    const url = `${this.baseUrl}/visualizar-pdf?ruta=${ruta}`;
    return this.http
      .get(url, { responseType: "blob" })
      .pipe(map((blob) => URL.createObjectURL(blob)));
  }

  devolverOficio(request: DevolverOficioRequestDTO): Observable<any> {
    return this.http.post<any>(`${this.baseUrl}/devolver-oficio`, request);
  }

  validarDuplicados(
    embargo: EmbargoValidarDTO,
  ): Observable<EmbargoRepetidoDTO> {
    return this.http
      .post<
        ApiResponse<EmbargoRepetidoDTO>
      >(`${this.baseUrl}/validar-duplicados`, embargo)
      .pipe(map((resp) => resp.data));
  }

  validarCliente(demandado: Demandado): Observable<Demandado>{
    return this.http
      .post<
        ApiResponse<Demandado>
      >(`${this.baseUrl}/verificar-clientes`, demandado)
      .pipe(map((resp) => resp.data));   
      console.log("que me responde", this.http
      .post<
        ApiResponse<Demandado>
      >(`${this.baseUrl}/verificar-clientes`, demandado)
      .pipe(map((resp) => resp.data)));
  }
}
