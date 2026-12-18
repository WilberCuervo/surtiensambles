import { Injectable } from '@angular/core';
import { HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, defer, Observable, of, switchMap, tap, throwError } from 'rxjs';
import { AuthService, MANAGED_LOGOUT } from '../services/auth.service';
import { environment } from '../../../environments/environment';

@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  constructor(private readonly auth: AuthService, private readonly router: Router) {}

  intercept(req: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    const path = this.gatewayPath(req.url);
    if (!path || this.isPublic(req.method, path) ||
        (path === environment.authApiPath + '/logout' && req.context.get(MANAGED_LOGOUT))) {
      return next.handle(req);
    }

    return defer(() => {
      if (!this.auth.hasSession()) return next.handle(req);
      const epoch = this.auth.getSessionEpoch();
      const token = this.auth.getToken();
      if (!token) {
        return this.renew(epoch).pipe(switchMap(() => this.send(req, next, epoch, true)));
      }
      return this.send(req, next, epoch, false);
    });
  }

  private send(req: HttpRequest<unknown>, next: HttpHandler, epoch: number, retried: boolean): Observable<HttpEvent<unknown>> {
    const token = this.auth.getToken();
    if (!this.auth.isCurrentEpoch(epoch) || !token) {
      return throwError(() => new Error('La sesión ya no está vigente.'));
    }

    return next.handle(req.clone({ setHeaders: { Authorization: 'Bearer ' + token } })).pipe(
      tap(() => {
        if (!this.auth.isCurrentEpoch(epoch)) throw new Error('Respuesta de una sesión anterior.');
      }),
      catchError(error => {
        if (!this.auth.isCurrentEpoch(epoch) || !(error instanceof HttpErrorResponse) || error.status !== 401) {
          return throwError(() => error);
        }
        if (retried) {
          if (this.auth.endSession(epoch)) void this.router.navigateByUrl('/login');
          return throwError(() => error);
        }
        const current = this.auth.getToken();
        const ready$ = current && current !== token ? of(void 0) : this.renew(epoch);
        return ready$.pipe(switchMap(() => this.send(req, next, epoch, true)));
      })
    );
  }

  private renew(epoch: number): Observable<void> {
    return this.auth.refreshSession(epoch).pipe(catchError(error => {
      if (this.auth.needsReauthentication(epoch)) void this.router.navigateByUrl('/login');
      return throwError(() => error);
    }));
  }

  private gatewayPath(raw: string): string | null {
    try {
      const gateway = new URL(environment.gatewayBaseUrl, document.baseURI);
      const target = new URL(raw, document.baseURI);
      const base = gateway.pathname.replace(/\/$/, '');
      if (target.origin !== gateway.origin || target.username || target.password ||
          !target.pathname.startsWith(base + '/api/')) return null;
      return target.pathname.slice(base.length).replace(/\/$/, '');
    } catch {
      return null;
    }
  }

  private isPublic(method: string, path: string): boolean {
    if (method !== 'POST') return false;
    const publicPaths = ['/login', '/mfa/verify', '/mfa/resend', '/refresh', '/register',
      '/password/recovery', '/password/reset', '/email/verification', '/email/verification/confirm'];
    return publicPaths.some(endpoint => path === environment.authApiPath + endpoint);
  }
}
