import { Injectable } from '@angular/core';
import { HttpClient, HttpContext, HttpContextToken, HttpErrorResponse } from '@angular/common/http';
import { BehaviorSubject, catchError, defer, finalize, map, Observable, of, ReplaySubject, share, switchMap, tap, throwError, timeout } from 'rxjs';
import { environment } from '../../../environments/environment';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface AuthResponse {
  token?: string;
  tokenType?: string;
  expiresAt?: string;
  expiresInSeconds?: number;
  refreshToken?: string;
  refreshExpiresAt?: string;
  sessionId?: string;
  challengeId?: string;
  mfaRequired: boolean;
}

export interface UserProfile {
  id: number;
  username: string;
  email: string;
  status: string;
  emailVerifiedAt: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface AuthSession {
  token: string;
  tokenType?: string;
  expiresAt?: string;
  expiresInSeconds?: number;
  refreshToken: string;
  refreshExpiresAt?: string;
  sessionId: string;
  profile: UserProfile | null;
}

export type LoginOutcome = 'authenticated' | 'mfa-required';

export type SessionState = 'anonymous' | 'mfa-pending' | 'authenticated' | 'refreshing' | 'unavailable' | 'expired';

// Logout manages its captured credentials explicitly, without interceptor retries.
export const MANAGED_LOGOUT = new HttpContextToken<boolean>(() => false);

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly authBaseUrl = `${environment.gatewayBaseUrl}${environment.authApiPath}`;
  private readonly profileUrl = `${environment.gatewayBaseUrl}/api/users/me`;
  private readonly sessionSubject = new BehaviorSubject<AuthSession | null>(null);
  private readonly mfaChallengeSubject = new BehaviorSubject<string | null>(null);
  private readonly stateSubject = new BehaviorSubject<SessionState>('anonymous');
  private refreshInFlight?: { epoch: number; result$: Observable<void> };
  private sessionEpoch = 0;
  private reauthenticationEpoch?: number;
  private expiryTimer?: ReturnType<typeof setTimeout>;

  readonly session$ = this.sessionSubject.asObservable();
  readonly profile$ = this.session$.pipe(map(session => session?.profile ?? null));
  readonly mfaChallenge$ = this.mfaChallengeSubject.asObservable();
  readonly state$ = this.stateSubject.asObservable();

  constructor(private readonly http: HttpClient) {}

  login(request: LoginRequest): Observable<LoginOutcome> {
    return defer(() => {
      this.endSession();
      const epoch = this.sessionEpoch;
      return this.http.post<AuthResponse>(`${this.authBaseUrl}/login`, request).pipe(
        switchMap(response => {
          this.assertCurrent(epoch);
          if (response.mfaRequired) {
            if (!response.challengeId) throw new Error('El servidor solicitó MFA sin desafío.');
            this.mfaChallengeSubject.next(response.challengeId);
            this.stateSubject.next('mfa-pending');
            return of('mfa-required' as const);
          }
          this.establishSession(response);
          return this.loadProfile().pipe(map(() => 'authenticated' as const));
        }),
        catchError(error => {
          this.endSession(epoch);
          return throwError(() => error);
        })
      );
    });
  }

  verifyMfa(code: string): Observable<void> {
    return defer(() => {
      const challengeId = this.mfaChallengeSubject.value;
      if (!challengeId) return throwError(() => new Error('No hay un desafío MFA activo.'));
      const epoch = ++this.sessionEpoch;
      return this.http.post<AuthResponse>(`${this.authBaseUrl}/mfa/verify`, { challengeId, code }).pipe(
        switchMap(response => {
          this.assertCurrent(epoch);
          this.establishSession(response);
          this.mfaChallengeSubject.next(null);
          return this.loadProfile().pipe(
            map(() => void 0),
            catchError(error => {
              this.endSession(epoch);
              return throwError(() => error);
            })
          );
        })
      );
    });
  }

  resendMfa(): Observable<void> {
    return defer(() => {
      const challengeId = this.mfaChallengeSubject.value;
      const epoch = this.sessionEpoch;
      if (!challengeId) return throwError(() => new Error('No hay un desafío MFA activo.'));
      return this.http.post<void>(`${this.authBaseUrl}/mfa/resend`, { challengeId }).pipe(
        tap(() => this.assertCurrent(epoch))
      );
    });
  }

  refreshSession(epoch = this.sessionEpoch): Observable<void> {
    return defer(() => {
      this.assertCurrent(epoch);
      if (this.refreshInFlight?.epoch === epoch) return this.refreshInFlight.result$;

      const session = this.sessionSubject.value;
      if (!session) return throwError(() => new Error('No hay una sesión renovable.'));
      if (!this.isFuture(session.refreshExpiresAt)) {
        this.invalidate(epoch, 'expired');
        return throwError(() => new Error('No hay una sesión renovable.'));
      }

      this.stateSubject.next('refreshing');
      const result$: Observable<void> = this.http.post<AuthResponse>(`${this.authBaseUrl}/refresh`, {
        refreshToken: session.refreshToken,
      }).pipe(
        timeout(20000),
        tap(response => {
          this.assertCurrent(epoch);
          if (response.sessionId !== session.sessionId || response.refreshToken === session.refreshToken) {
            throw new Error('La renovación no contiene una rotación válida.');
          }
          this.establishSession(response, this.sessionSubject.value?.profile ?? null);
        }),
        map(() => void 0),
        catchError(error => {
          // An ambiguous response may have consumed the refresh token on the server.
          const rejected = error instanceof HttpErrorResponse &&
            (error.status === 401 || error.error?.code === 'INVALID_REFRESH_TOKEN');
          this.invalidate(epoch, rejected ? 'anonymous' : 'unavailable');
          return throwError(() => error);
        }),
        finalize(() => {
          if (this.refreshInFlight?.result$ === result$) this.refreshInFlight = undefined;
        }),
        share({ connector: () => new ReplaySubject<void>(1), resetOnError: false,
          resetOnComplete: false, resetOnRefCountZero: false })
      );
      this.refreshInFlight = { epoch, result$ };
      return result$;
    });
  }

  loadProfile(): Observable<UserProfile> {
    return defer(() => {
      const epoch = this.sessionEpoch;
      const id = this.sessionSubject.value?.sessionId;
      if (!id) return throwError(() => new Error('No hay una sesión autenticada.'));
      return this.http.get<UserProfile>(this.profileUrl).pipe(tap(profile => {
        this.assertCurrent(epoch);
        const session = this.sessionSubject.value;
        if (!session || session.sessionId !== id) throw new Error('La sesión cambió.');
        this.sessionSubject.next({ ...session, profile });
      }));
    });
  }

  logout(): Observable<void> {
    return defer(() => {
      const epoch = this.sessionEpoch;
      if (this.hasSession() && !this.getToken()) {
        return this.refreshSession(epoch).pipe(switchMap(() => this.revokeSession(epoch)));
      }
      return this.revokeSession(epoch);
    });
  }

  private revokeSession(epoch: number): Observable<void> {
    this.assertCurrent(epoch);
    const session = this.sessionSubject.value;
    const token = this.getToken();
    this.endSession(epoch);
    if (!session || !token) return of(void 0);
    return this.http.post<void>(`${this.authBaseUrl}/logout`, { refreshToken: session.refreshToken }, {
      headers: { Authorization: `Bearer ${token}` },
      context: new HttpContext().set(MANAGED_LOGOUT, true),
    });
  }

  hasPendingMfa(): boolean { return this.mfaChallengeSubject.value !== null; }

  cancelMfa(): void {
    if (this.hasPendingMfa()) this.endSession();
  }

  getSessionEpoch(): number { return this.sessionEpoch; }

  isCurrentEpoch(epoch: number): boolean { return this.sessionEpoch === epoch; }

  needsReauthentication(epoch: number): boolean {
    return this.reauthenticationEpoch === epoch && this.sessionEpoch === epoch + 1;
  }

  hasSession(): boolean { return this.sessionSubject.value !== null; }

  getToken(): string | null {
    return this.getTokenRemainingMs() > 0 ? this.sessionSubject.value?.token ?? null : null;
  }

  isLoggedIn(): Observable<boolean> {
    return this.state$.pipe(map(() => this.isLoggedInSync()));
  }

  isLoggedInSync(): boolean { return this.getToken() !== null; }

  endSession(epoch = this.sessionEpoch): boolean {
    if (!this.isCurrentEpoch(epoch)) return false;
    this.reauthenticationEpoch = undefined;
    this.clearSession('anonymous');
    return true;
  }

  getDecodedToken(): any {
    const token = this.getToken();
    if (!token) return null;
    try {
      const payload = token.split('.')[1];
      const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64.padEnd(base64.length + (4 - (base64.length % 4)) % 4, '=');
      return JSON.parse(atob(padded));
    } catch { return null; }
  }

  getAuthorities(): string[] {
    const permissions = this.getDecodedToken()?.permissions;
    return Array.isArray(permissions) ? permissions.filter((value): value is string => typeof value === 'string') : [];
  }

  getTokenRemainingMs(): number {
    const expiresAt = Date.parse(this.sessionSubject.value?.expiresAt ?? '');
    return Number.isFinite(expiresAt) ? Math.max(0, expiresAt - Date.now()) : 0;
  }

  private isFuture(date?: string): boolean { return Date.parse(date ?? '') > Date.now(); }

  private assertCurrent(epoch: number): void {
    if (!this.isCurrentEpoch(epoch)) throw new Error('La operación pertenece a una sesión anterior.');
  }

  private invalidate(epoch: number, state: SessionState): void {
    if (!this.isCurrentEpoch(epoch)) return;
    this.reauthenticationEpoch = epoch;
    this.clearSession(state);
  }

  private clearSession(state: SessionState): void {
    this.sessionEpoch++;
    clearTimeout(this.expiryTimer);
    this.refreshInFlight = undefined;
    this.sessionSubject.next(null);
    this.mfaChallengeSubject.next(null);
    this.stateSubject.next(state);
  }

  private establishSession(response: AuthResponse, profile: UserProfile | null = null): void {
    if (response.mfaRequired || !response.token || !response.refreshToken || !response.sessionId ||
        !this.isFuture(response.expiresAt) || !this.isFuture(response.refreshExpiresAt)) {
      throw new Error('La respuesta de autenticación no contiene una sesión válida.');
    }
    clearTimeout(this.expiryTimer);
    this.sessionSubject.next({
      token: response.token, tokenType: response.tokenType, expiresAt: response.expiresAt,
      expiresInSeconds: response.expiresInSeconds, refreshToken: response.refreshToken,
      refreshExpiresAt: response.refreshExpiresAt, sessionId: response.sessionId, profile,
    });
    this.stateSubject.next('authenticated');
    const epoch = this.sessionEpoch;
    this.expiryTimer = setTimeout(() => {
      if (this.isCurrentEpoch(epoch) && !this.getToken()) {
        this.stateSubject.next(this.refreshInFlight ? 'refreshing' : 'expired');
      }
    }, this.getTokenRemainingMs());
  }
}
