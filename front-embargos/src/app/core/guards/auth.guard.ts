import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, defer, filter, map, Observable, of, switchMap, take } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { authenticationRedirect } from '../navigation/return-url';

export function resolveNavigationSession(auth: AuthService): Observable<boolean> {
  return defer(() => {
    const epoch = auth.getSessionEpoch();
    return auth.state$.pipe(take(1), switchMap(state => {
      if (state === 'refreshing') {
        return auth.state$.pipe(filter(value => value !== 'refreshing'), take(1),
          map(() => auth.isCurrentEpoch(epoch) && auth.isLoggedInSync()));
      }
      if (state === 'authenticated' && auth.isLoggedInSync()) return of(true);
      if ((state === 'expired' || state === 'authenticated') && auth.hasSession()) {
        return auth.refreshSession(epoch).pipe(
          map(() => auth.isCurrentEpoch(epoch) && auth.isLoggedInSync()),
          catchError(() => of(false)));
      }
      return of(false);
    }));
  });
}

export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return resolveNavigationSession(auth).pipe(map(valid =>
    valid || authenticationRedirect(router, auth.hasPendingMfa(), state.url)));
};
