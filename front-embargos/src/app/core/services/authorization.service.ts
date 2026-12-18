import { inject, Injectable } from '@angular/core';
import { ActivatedRouteSnapshot, Route, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';

export type PermissionPolicy = 'ALL' | 'ANY';
export type RouteAccess =
  | { kind: 'authenticated' }
  | { kind: 'permissions'; permissions: readonly string[]; policy?: PermissionPolicy };

export const AUTHENTICATED_ACCESS = { kind: 'authenticated' } as const satisfies RouteAccess;

function isPermission(value: unknown): value is string {
  return typeof value === 'string' && value.length <= 100 && value.trim() === value &&
    /^[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*$/.test(value);
}

@Injectable({ providedIn: 'root' })
export class AuthorizationService {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  readonly changes$ = this.auth.state$;
  readonly permissions$ = this.changes$.pipe(map(() => this.permissions()));

  private permissions(): readonly string[] {
    const claim: unknown = this.auth.getDecodedToken()?.permissions;
    return Array.isArray(claim) && claim.every(isPermission) ? [...new Set(claim)] : [];
  }

  hasPermission(permission: string): boolean {
    return this.auth.isLoggedInSync() && isPermission(permission) && this.permissions().includes(permission);
  }

  hasAnyPermission(permissions: readonly string[]): boolean {
    return this.auth.isLoggedInSync() && Array.isArray(permissions) && permissions.length > 0 &&
      permissions.every(isPermission) && permissions.some(permission => this.hasPermission(permission));
  }

  hasAllPermissions(permissions: readonly string[]): boolean {
    return this.auth.isLoggedInSync() && Array.isArray(permissions) && permissions.length > 0 &&
      permissions.every(permission => this.hasPermission(permission));
  }

  allows(access: unknown): boolean {
    if (!this.auth.isLoggedInSync() || !access || typeof access !== 'object') return false;
    const requirement = access as Partial<{ kind: string; permissions: readonly string[]; policy: PermissionPolicy }>;
    if (requirement.kind === 'authenticated') {
      return !('permissions' in requirement) && !('policy' in requirement);
    }
    if (requirement.kind !== 'permissions' || !Array.isArray(requirement.permissions)) return false;
    if (requirement.policy === undefined || requirement.policy === 'ALL') return this.hasAllPermissions(requirement.permissions);
    return requirement.policy === 'ANY' && this.hasAnyPermission(requirement.permissions);
  }

  allowsRoute(route: ActivatedRouteSnapshot): boolean {
    return route.pathFromRoot.filter(snapshot => snapshot.routeConfig !== null)
      .every(snapshot => this.allows(snapshot.routeConfig?.data?.['access']));
  }

  // Static menu destinations use the same route metadata; unknown routes fail closed.
  allowsMenuRoute(url: string): boolean {
    if (!this.auth.isLoggedInSync()) return false;
    const segments = url.split('/').filter(Boolean);
    if (segments[0] !== 'app') return false;
    let routes: readonly Route[] = this.router.config;
    for (const segment of segments) {
      const route = routes.find(candidate => candidate.path === segment);
      if (!route || !this.allows(route.data?.['access'])) return false;
      routes = route.children ?? [];
    }
    return true;
  }
}
