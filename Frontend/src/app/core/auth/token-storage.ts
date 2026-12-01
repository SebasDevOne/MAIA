import { Injectable } from '@angular/core';

/** Clave del refresh token en localStorage. Se escucha en el evento `storage` entre pestañas. */
export const REFRESH_TOKEN_KEY = 'maia.refreshToken';

/**
 * Dónde vive cada token:
 * - access token: solo en memoria (SessionService). Se pierde al recargar y se recupera con el refresh.
 * - refresh token: en localStorage, compartido por todas las pestañas. No se usa sessionStorage porque
 *   duplicar una pestaña copia su contenido y las dos acabarían reutilizando el mismo token de un solo
 *   uso, lo que cierra la sesión. Riesgo: un XSS podría leerlo (ver README, "Seguridad").
 */
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  getRefreshToken(): string | null {
    try {
      return localStorage.getItem(REFRESH_TOKEN_KEY);
    } catch {
      return null;
    }
  }

  setRefreshToken(token: string): void {
    try {
      localStorage.setItem(REFRESH_TOKEN_KEY, token);
    } catch {
      // Sin almacenamiento: la sesión dura lo que dure la pestaña.
    }
  }

  clear(): void {
    try {
      localStorage.removeItem(REFRESH_TOKEN_KEY);
    } catch {
      // Nada que limpiar.
    }
  }
}
