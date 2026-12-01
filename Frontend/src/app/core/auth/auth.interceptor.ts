import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandlerFn,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { inject } from '@angular/core';
import { APP_CONFIG } from '@shared/util/app-config';
import { catchError, from, Observable, switchMap, throwError } from 'rxjs';
import { isPublicAuthUrl } from './auth-api';
import { SessionService } from './session.service';

function withBearer(req: HttpRequest<unknown>, token: string | null): HttpRequest<unknown> {
  return token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;
}

/**
 * Añade el Bearer a las peticiones de la API (salvo register, login, refresh y logout).
 * Ante un 401: renueva una sola vez, reintenta la petición una sola vez y, si vuelve a fallar,
 * cierra la sesión local y lleva a login con `returnUrl`.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const api = inject(APP_CONFIG).apiUrl;
  const session = inject(SessionService);

  const isApi = req.url.startsWith(api + '/') || req.url.includes(api + '/');
  if (!isApi || isPublicAuthUrl(req.url, api)) return next(req);

  return from(session.validAccessToken()).pipe(
    switchMap((token) =>
      next(withBearer(req, token)).pipe(
        catchError((error: unknown) => handle401(error, token, req, next, session)),
      ),
    ),
  );
};

function handle401(
  error: unknown,
  usedToken: string | null,
  req: HttpRequest<unknown>,
  next: HttpHandlerFn,
  session: SessionService,
): Observable<HttpEvent<unknown>> {
  if (!(error instanceof HttpErrorResponse) || error.status !== 401) return throwError(() => error);
  if (!usedToken) {
    // Sin token no hay nada que renovar: la sesión no existe.
    if (session.isAuthenticated()) void session.expire();
    return throwError(() => error);
  }
  return from(session.refresh(usedToken)).pipe(
    switchMap((ok) => {
      if (!ok) {
        void session.expire();
        return throwError(() => error);
      }
      return next(withBearer(req, session.currentAccessToken())).pipe(
        catchError((retryError: unknown) => {
          if (retryError instanceof HttpErrorResponse && retryError.status === 401) {
            void session.expire();
          }
          return throwError(() => retryError);
        }),
      );
    }),
  );
}
