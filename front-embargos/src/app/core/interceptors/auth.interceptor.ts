import { Injectable } from '@angular/core';
import { HttpErrorResponse, HttpEvent, HttpHandler, HttpInterceptor, HttpRequest } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, Observable, switchMap, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  private redirectingToLogin = false;

  constructor(
    private readonly authService: AuthService,
    private readonly router: Router,
  ) {}

  intercept(req: HttpRequest<unknown>, next: HttpHandler): Observable<HttpEvent<unknown>> {
    const request = this.withAccessToken(req);

    return next.handle(request).pipe(
      catchError(error => {
        if (!(error instanceof HttpErrorResponse) || error.status !== 401 || this.isUnauthenticatedEndpoint(req.url) || !this.authService.getToken()) {
          return throwError(() => error);
        }

        return this.authService.refreshSession().pipe(
          switchMap(() => {
            const refreshedToken = this.authService.getToken();
            if (!refreshedToken) {
              return this.closeSession(error);
            }

            return next.handle(req.clone({ setHeaders: { Authorization: `Bearer ${refreshedToken}` } })).pipe(
              catchError(retryError => {
                if (retryError instanceof HttpErrorResponse && retryError.status === 401) {
                  return this.closeSession(retryError);
                }
                return throwError(() => retryError);
              })
            );
          }),
          catchError(refreshError => this.closeSession(refreshError))
        );
      })
    );
  }

  private withAccessToken(req: HttpRequest<unknown>): HttpRequest<unknown> {
    const token = this.authService.getToken();
    if (!token || this.isUnauthenticatedEndpoint(req.url)) {
      return req;
    }
    return req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }

  private isUnauthenticatedEndpoint(url: string): boolean {
    return url.includes('/api/auth/login')
      || url.includes('/api/auth/mfa/verify')
      || url.includes('/api/auth/mfa/resend')
      || url.includes('/api/auth/refresh');
  }

  private closeSession(error: unknown): Observable<never> {
    this.authService.endSession();
    this.redirectToLogin();
    return throwError(() => error);
  }

  private redirectToLogin(): void {
    if (this.redirectingToLogin) return;
    this.redirectingToLogin = true;
    void this.router.navigateByUrl('/login').finally(() => { this.redirectingToLogin = false; });
  }
}
