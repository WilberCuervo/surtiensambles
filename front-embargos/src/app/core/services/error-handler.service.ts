import { Injectable } from '@angular/core';
import { MatDialog } from '@angular/material/dialog';
import { MessageDialogComponent } from '../../shared/components/message-dialog/message-dialog.component';

export interface ErrorHandlerOptions {
  title?: string;
  defaultMessage?: string;

  afterClose?: (status: number | undefined) => void;
}

@Injectable({
  providedIn: 'root'
})
export class ErrorHandlerService {


  constructor(private dialog: MatDialog) { }

  handle(err: any, options?: ErrorHandlerOptions) {

    const status: number | undefined = err?.status;

    // 🔹 1. Intentar obtener mensaje del backend (ResponseController)
    let backendMessage: string | undefined =
      err?.error?.message ||
      err?.error?.data?.message ||
      (typeof err?.error === 'string' ? err.error : undefined);
debugger
      let path: string | undefined =
      err?.error?.path ||
      err?.error?.data?.path ||
      (typeof err?.error === 'string' ? err.error : undefined);

    // 🔹 2. Fallback por status
    let message = backendMessage || this.getMessageByStatus(status);

    // 🔹 3. Último fallback
    if (!message) {
      message = options?.defaultMessage || 'Ha ocurrido un error inesperado.';
    }

    const ref = this.dialog.open(MessageDialogComponent, {      
      width: '520px',
      panelClass: ['enterprise-dialog-panel'],
      data: {
        title: options?.title || 'Error',
        message, 
        isError: true
      }      
    });
    console.log(path);
    ref.afterClosed().subscribe(() => {
      options?.afterClose?.(status);
    });
  }

  private getMessageByStatus(status?: number): string {

    if (!status) return 'Error desconocido.';

    switch (status) {
      case 0:
        return 'No fue posible conectar con el servidor.\nVerifique su conexión o comuníquese con soporte.';

      case 400:
        return 'La información enviada no es válida.';

      case 401:
        return 'Sesión inválida o credenciales incorrectas.';

      case 403:
        return 'No tiene permisos para realizar esta acción.';

      case 423:
        return 'La cuenta se encuentra bloqueada.';

      case 404:
        return 'El recurso solicitado no existe.';

      default:
        if (status >= 500) {
          return 'El servidor presenta problemas. Intente más tarde.';
        }

        return 'Ha ocurrido un error inesperado.';
    }
  }

}
