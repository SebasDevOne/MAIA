import { inject } from '@angular/core';
import { CanMatchFn, Route, Router, UrlSegment, UrlTree } from '@angular/router';
import { RoleName } from '@shared/domain/enums';
import { safeReturnUrl } from './home-path';
import { SessionService } from './session.service';

/** Guards funcionales con `canMatch`: si no pasan, el código de esa ruta ni se descarga. */

function attemptedUrl(router: Router, segments: UrlSegment[]): string {
  const nav = router.currentNavigation();
  if (nav) return router.serializeUrl(nav.extractedUrl);
  return '/' + segments.map((s) => s.path).join('/');
}

function toLogin(router: Router, segments: UrlSegment[]): UrlTree {
  const returnUrl = safeReturnUrl(attemptedUrl(router, segments));
  return router.createUrlTree(['/ingresar'], {
    queryParams: returnUrl ? { returnUrl } : {},
  });
}

/** Exige sesión iniciada. */
export const authGuard: CanMatchFn = (_route: Route, segments: UrlSegment[]) => {
  const session = inject(SessionService);
  const router = inject(Router);
  return session.isAuthenticated() ? true : toLogin(router, segments);
};

/** Exige sesión y uno de los roles indicados; con otro rol lleva a "sin permiso". */
export function roleGuard(...roles: RoleName[]): CanMatchFn {
  return (_route: Route, segments: UrlSegment[]) => {
    const session = inject(SessionService);
    const router = inject(Router);
    if (!session.isAuthenticated()) return toLogin(router, segments);
    const role = session.role();
    return role && roles.includes(role) ? true : router.createUrlTree(['/sin-permiso']);
  };
}

/** Para login y registro: con sesión iniciada lleva a la portada del rol. */
export const guestGuard: CanMatchFn = () => {
  const session = inject(SessionService);
  const router = inject(Router);
  return session.isAuthenticated() ? router.createUrlTree([session.homePath()]) : true;
};
