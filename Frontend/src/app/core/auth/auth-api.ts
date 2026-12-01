import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Profile } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { Observable } from 'rxjs';
import { LoginRequest, TokenResponse } from './auth.models';

/** Rutas de `/auth` que se envían sin `Authorization` (un Bearer vencido en ellas produce 401). */
export const PUBLIC_AUTH_PATHS = ['/auth/register', '/auth/login', '/auth/refresh', '/auth/logout'];

export function isPublicAuthUrl(url: string, apiUrl: string): boolean {
  const path = url.split('?')[0];
  return PUBLIC_AUTH_PATHS.some((p) => path === apiUrl + p || path.endsWith(apiUrl + p));
}

/** Llamadas HTTP de la sesión. Solo las usa SessionService. */
@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  login(body: LoginRequest): Observable<TokenResponse> {
    return this.http.post<TokenResponse>(`${this.api}/auth/login`, body);
  }

  refresh(refreshToken: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>(`${this.api}/auth/refresh`, { refreshToken });
  }

  logout(refreshToken: string): Observable<void> {
    return this.http.post<void>(`${this.api}/auth/logout`, { refreshToken });
  }

  logoutAll(): Observable<void> {
    return this.http.post<void>(`${this.api}/auth/logout-all`, null);
  }

  me(): Observable<Profile> {
    return this.http.get<Profile>(`${this.api}/me`);
  }
}
