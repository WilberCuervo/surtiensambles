import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { AuthorizationService } from '../services/authorization.service';
import { authenticationRedirect } from '../navigation/return-url';
import { resolveNavigationSession } from './auth.guard';

export const permissionGuard: CanActivateFn = (route, state) => {
  const auth = inject(AuthService);
  const authorization = inject(AuthorizationService);
  const router = inject(Router);
  return resolveNavigationSession(auth).pipe(map(valid => {
    if (!valid) return authenticationRedirect(router, auth.hasPendingMfa(), state.url);
    return authorization.allowsRoute(route) || router.parseUrl('/app/access-denied');
  }));
};
