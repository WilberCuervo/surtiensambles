import { PRIMARY_OUTLET, Router, UrlTree } from '@angular/router';

export function safeReturnUrl(router: Router, value: unknown): string {
  if (typeof value !== 'string' || !value.startsWith('/app') ||
      /[\\\u0000-\u001f\u007f]/.test(value)) return '/app/dashboard';
  try {
    const tree = router.parseUrl(value);
    const group = tree.root.children[PRIMARY_OUTLET];
    if (!group || group.segments[0]?.path !== 'app' ||
        Object.keys(tree.root.children).length !== 1 || Object.keys(group.children).length ||
        group.segments.some(segment => /[/\\\u0000-\u001f\u007f]/.test(segment.path) ||
          segment.path === '.' || segment.path === '..')) return '/app/dashboard';
    return router.serializeUrl(tree);
  } catch {
    return '/app/dashboard';
  }
}

export function authenticationRedirect(router: Router, pendingMfa: boolean, requested: string): UrlTree {
  return router.createUrlTree([pendingMfa ? '/mfa' : '/login'], {
    queryParams: { returnUrl: safeReturnUrl(router, requested) }
  });
}
