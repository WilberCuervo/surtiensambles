import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { BehaviorSubject, catchError, finalize, map, Observable, of, shareReplay, switchMap, tap, throwError } from 'rxjs';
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

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly authBaseUrl = `${environment.gatewayBaseUrl}${environment.authApiPath}`;
  private readonly profileUrl = `${environment.gatewayBaseUrl}/api/users/me`;
  private readonly sessionSubject = new BehaviorSubject<AuthSession | null>(null);
  private readonly mfaChallengeSubject = new BehaviorSubject<string | null>(null);
  private refreshInFlight$?: Observable<void>;
  private sessionEpoch = 0;

  readonly session$ = this.sessionSubject.asObservable();
  readonly profile$ = this.session$.pipe(map(session => session?.profile ?? null));
  readonly mfaChallenge$ = this.mfaChallengeSubject.asObservable();

  constructor(private readonly http: HttpClient) {}

  login(request: LoginRequest): Observable<LoginOutcome> {
    this.endSession();

    return this.http.post<AuthResponse>(`${this.authBaseUrl}/login`, request).pipe(
      switchMap(response => {
        if (response.mfaRequired) {
          if (!response.challengeId) {
            return throwError(() => new Error('El servidor solicitó MFA sin identificar el desafío.'));
          }
          this.mfaChallengeSubject.next(response.challengeId);
          return of('mfa-required' as const);
        }

        this.establishSession(response);
        return this.loadProfile().pipe(
          map(() => 'authenticated' as const),
          catchError(error => {
            this.endSession();
            return throwError(() => error);
          })
        );
      })
    );
  }

  verifyMfa(code: string): Observable<void> {
    const challengeId = this.mfaChallengeSubject.value;
    if (!challengeId) {
      return throwError(() => new Error('No hay un desafío MFA activo.'));
    }

    return this.http.post<AuthResponse>(`${this.authBaseUrl}/mfa/verify`, { challengeId, code }).pipe(
      tap(response => {
        this.establishSession(response);
        this.mfaChallengeSubject.next(null);
      }),
      switchMap(() => this.loadProfile().pipe(
        map(() => void 0),
        catchError(error => {
          this.endSession();
          return throwError(() => error);
        })
      ))
    );
  }

  resendMfa(): Observable<void> {
    const challengeId = this.mfaChallengeSubject.value;
    if (!challengeId) {
      return throwError(() => new Error('No hay un desafío MFA activo.'));
    }

    return this.http.post<void>(`${this.authBaseUrl}/mfa/resend`, { challengeId });
  }

  refreshSession(): Observable<void> {
    const session = this.sessionSubject.value;
    if (!session?.refreshToken) {
      this.endSession();
      return throwError(() => new Error('No hay una sesión renovable.'));
    }

    if (!this.refreshInFlight$) {
      const refreshEpoch = this.sessionEpoch;
      this.refreshInFlight$ = this.http.post<AuthResponse>(`${this.authBaseUrl}/refresh`, { refreshToken: session.refreshToken }).pipe(
        tap(response => {
          if (this.sessionEpoch !== refreshEpoch) {
            throw new Error('La sesión fue cerrada durante la renovación.');
          }
          this.establishSession(response, session.profile);
        }),
        map(() => void 0),
        catchError(error => {
          this.endSession();
          return throwError(() => error);
        }),
        finalize(() => { this.refreshInFlight$ = undefined; }),
        shareReplay({ bufferSize: 1, refCount: false })
      );
    }

    return this.refreshInFlight$;
  }

  loadProfile(): Observable<UserProfile> {
    const expectedSessionId = this.sessionSubject.value?.sessionId;
    if (!expectedSessionId) {
      return throwError(() => new Error('No hay una sesión autenticada para consultar el perfil.'));
    }

    return this.http.get<UserProfile>(this.profileUrl).pipe(
      tap(profile => {
        const currentSession = this.sessionSubject.value;
        if (currentSession?.sessionId === expectedSessionId) {
          this.sessionSubject.next({ ...currentSession, profile });
        }
      })
    );
  }

  logout(): Observable<void> {
    const session = this.sessionSubject.value;
    if (!session) {
      this.endSession();
      return of(void 0);
    }

    return this.http.post<void>(`${this.authBaseUrl}/logout`, { refreshToken: session.refreshToken }).pipe(
      finalize(() => this.endSession())
    );
  }

  hasPendingMfa(): boolean {
    return this.mfaChallengeSubject.value !== null;
  }

  cancelMfa(): void {
    this.mfaChallengeSubject.next(null);
  }

  getToken(): string | null {
    return this.sessionSubject.value?.token ?? null;
  }

  isLoggedIn(): Observable<boolean> {
    return this.session$.pipe(map(session => session !== null));
  }

  isLoggedInSync(): boolean {
    return this.sessionSubject.value !== null;
  }

  endSession(): void {
    this.sessionEpoch++;
    this.sessionSubject.next(null);
    this.cancelMfa();
  }

  getDecodedToken(): any {
    const token = this.getToken();
    if (!token) return null;

    try {
      const payload = token.split('.')[1];
      const base64 = payload.replace(/-/g, '+').replace(/_/g, '/');
      const padded = base64.padEnd(base64.length + (4 - (base64.length % 4)) % 4, '=');
      return JSON.parse(atob(padded));
    } catch {
      return null;
    }
  }

  getAuthorities(): string[] {
    const permissions = this.getDecodedToken()?.permissions;
    return Array.isArray(permissions) ? permissions.filter((permission): permission is string => typeof permission === 'string') : [];
  }

  getTokenRemainingMs(): number {
    const expiresAt = this.sessionSubject.value?.expiresAt;
    if (!expiresAt) return 0;
    const expiresAtMs = Date.parse(expiresAt);
    return Number.isNaN(expiresAtMs) ? 0 : Math.max(0, expiresAtMs - Date.now());
  }

  private establishSession(response: AuthResponse, profile: UserProfile | null = null): void {
    if (response.mfaRequired || !response.token || !response.refreshToken || !response.sessionId) {
      throw new Error('La respuesta de autenticación no contiene una sesión válida.');
    }

    this.sessionSubject.next({
      token: response.token,
      tokenType: response.tokenType,
      expiresAt: response.expiresAt,
      expiresInSeconds: response.expiresInSeconds,
      refreshToken: response.refreshToken,
      refreshExpiresAt: response.refreshExpiresAt,
      sessionId: response.sessionId,
      profile,
    });
  }
}
