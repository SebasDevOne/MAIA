import { HttpErrorResponse } from '@angular/common/http';
import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { CatalogService } from '@shared/data-access/catalog.service';
import { RoleName } from '@shared/domain/enums';
import { Profile } from '@shared/domain/models';
import { firstValueFrom } from 'rxjs';
import { AuthApi } from './auth-api';
import { decodeClaims, LoginRequest, SessionStatus, TokenResponse } from './auth.models';
import { homePathFor, safeReturnUrl } from './home-path';
import { SessionLock } from './session-lock';
import { REFRESH_TOKEN_KEY, TokenStorage } from './token-storage';

/** Margen para renovar antes del vencimiento real del access token (relojes desfasados, latencia). */
const EXPIRY_SKEW_MS = 15_000;

/**
 * Sesión del usuario: única pieza de estado global.
 *
 * Reglas que protege (el refresh token es de un solo uso y reutilizarlo cierra TODA la sesión):
 * 1. Una sola renovación en vuelo por pestaña: las peticiones concurrentes esperan la misma promesa.
 * 2. Entre pestañas, la renovación corre dentro de un Web Lock y relee el token guardado, porque otra
 *    pestaña pudo haberlo rotado mientras esta esperaba.
 * 3. Si el refresh responde 401, se cierra la sesión local. Ante un error de red no se reintenta solo
 *    con el mismo token (no sabemos si el servidor alcanzó a consumirlo).
 * 4. Cerrar sesión en una pestaña la cierra en todas (evento `storage`).
 */
@Injectable({ providedIn: 'root' })
export class SessionService {
  private readonly api = inject(AuthApi);
  private readonly storage = inject(TokenStorage);
  private readonly lock = inject(SessionLock);
  private readonly router = inject(Router);
  private readonly catalogs = inject(CatalogService);

  private readonly _status = signal<SessionStatus>('unknown');
  private readonly _profile = signal<Profile | null>(null);
  private accessToken: string | null = null;
  private accessExpiresAt = 0;
  /** Refresh token que esta pestaña conoce (para detectar rotaciones hechas por otra). */
  private knownRefreshToken: string | null = null;
  private refreshInFlight: Promise<boolean> | null = null;

  readonly status = this._status.asReadonly();
  readonly profile = this._profile.asReadonly();
  readonly isAuthenticated = computed(() => this._status() === 'authenticated');
  readonly role = computed<RoleName | null>(() => this._profile()?.role ?? null);

  constructor() {
    const onStorage = (event: StorageEvent) => this.onStorage(event);
    globalThis.addEventListener?.('storage', onStorage);
    inject(DestroyRef).onDestroy(() => globalThis.removeEventListener?.('storage', onStorage));
  }

  // ---------------------------------------------------------------- ciclo de vida

  /** Inicializador de la app: si hay refresh token guardado, restaura la sesión antes de los guards. */
  async restore(): Promise<void> {
    if (!this.storage.getRefreshToken()) {
      this._status.set('anonymous');
      return;
    }
    const ok = await this.refresh(null);
    if (!ok) {
      this._status.set('anonymous');
      return;
    }
    await this.loadProfile();
  }

  async login(credentials: LoginRequest): Promise<Profile> {
    const tokens = await firstValueFrom(this.api.login(credentials));
    this.applyTokens(tokens);
    const profile = await this.loadProfile();
    if (!profile) throw new Error('No se pudo cargar el perfil');
    return profile;
  }

  /** Cierra esta sesión en el servidor (sin Bearer) y en todas las pestañas. */
  async logout(): Promise<void> {
    const refresh = this.storage.getRefreshToken() ?? this.knownRefreshToken;
    this.clearLocal();
    if (refresh) {
      try {
        await firstValueFrom(this.api.logout(refresh));
      } catch {
        // El 204 llega aunque el token no exista; si no hay red, la sesión local ya quedó cerrada.
      }
    }
    await this.router.navigateByUrl('/ingresar');
  }

  /** Cierra todas las sesiones del usuario en todos sus dispositivos. */
  async logoutAll(): Promise<void> {
    try {
      await firstValueFrom(this.api.logoutAll());
    } finally {
      this.clearLocal();
      await this.router.navigateByUrl('/ingresar');
    }
  }

  /** La sesión ya no sirve (401 tras renovar): limpia y lleva a login conservando la ruta interna. */
  async expire(returnUrl?: string): Promise<void> {
    this.clearLocal();
    const target = safeReturnUrl(returnUrl ?? this.router.url);
    await this.router.navigate(['/ingresar'], {
      queryParams: target ? { returnUrl: target } : {},
    });
  }

  homePath(): string {
    return homePathFor(this.role());
  }

  // ---------------------------------------------------------------- tokens

  /** Token vigente para una petición; si venció, intenta renovarlo primero. */
  async validAccessToken(): Promise<string | null> {
    if (this.accessToken && Date.now() < this.accessExpiresAt - EXPIRY_SKEW_MS) {
      return this.accessToken;
    }
    if (!this.accessToken && this._status() !== 'authenticated') return null;
    const ok = await this.refresh(this.accessToken);
    return ok ? this.accessToken : null;
  }

  currentAccessToken(): string | null {
    return this.accessToken;
  }

  /**
   * Renueva el access token. `failedToken` es el token con el que falló la petición: si ya hay
   * otro distinto (alguien renovó mientras tanto), no se vuelve a renovar.
   * Devuelve true si hay un access token utilizable al terminar.
   */
  refresh(failedToken: string | null): Promise<boolean> {
    if (failedToken !== null && this.accessToken && this.accessToken !== failedToken) {
      return Promise.resolve(true);
    }
    this.refreshInFlight ??= this.lock
      .run(() => this.doRefresh())
      .finally(() => (this.refreshInFlight = null));
    return this.refreshInFlight;
  }

  private async doRefresh(): Promise<boolean> {
    // Dentro del candado se relee lo guardado: otra pestaña pudo haber rotado el token.
    const stored = this.storage.getRefreshToken();
    if (!stored) {
      this.clearLocal();
      return false;
    }
    try {
      const tokens = await firstValueFrom(this.api.refresh(stored));
      this.applyTokens(tokens);
      return true;
    } catch (error) {
      if (error instanceof HttpErrorResponse && (error.status === 401 || error.status === 400)) {
        // Token inválido, vencido o ya usado: la sesión terminó.
        this.clearLocal();
      }
      // Error de red o 5xx: no se reintenta en automático con el mismo token.
      return false;
    }
  }

  private applyTokens(tokens: TokenResponse): void {
    this.accessToken = tokens.accessToken;
    const exp = decodeClaims(tokens.accessToken)?.exp;
    this.accessExpiresAt = exp ? exp * 1000 : Date.now() + tokens.expiresIn * 1000;
    this.knownRefreshToken = tokens.refreshToken;
    this.storage.setRefreshToken(tokens.refreshToken);
  }

  private async loadProfile(): Promise<Profile | null> {
    try {
      const profile = await firstValueFrom(this.api.me());
      this._profile.set(profile);
      this._status.set('authenticated');
      return profile;
    } catch {
      // Sin perfil no hay forma de pintar la app: se trata como sesión no válida.
      if (this._status() !== 'anonymous') this.clearLocal();
      return null;
    }
  }

  private clearLocal(): void {
    this.accessToken = null;
    this.accessExpiresAt = 0;
    this.knownRefreshToken = null;
    this.storage.clear();
    this._profile.set(null);
    this._status.set('anonymous');
    this.catalogs.clear();
  }

  // ---------------------------------------------------------------- pestañas

  private onStorage(event: StorageEvent): void {
    if (event.key !== REFRESH_TOKEN_KEY && event.key !== null) return;
    if (event.newValue === null && this._status() === 'authenticated') {
      // Otra pestaña cerró la sesión.
      this.accessToken = null;
      this.knownRefreshToken = null;
      this._profile.set(null);
      this._status.set('anonymous');
      this.catalogs.clear();
      void this.router.navigateByUrl('/ingresar');
    } else if (event.newValue && this._status() === 'anonymous') {
      // Otra pestaña inició sesión: esta la adopta.
      void this.restore().then(() => {
        if (this.isAuthenticated()) void this.router.navigateByUrl(this.homePath());
      });
    }
  }
}
