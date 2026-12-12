import { InjectionToken } from '@angular/core';

declare const __MAIA_API_URL__: string;

/** Valores de entorno que el resto del código lee de un solo lugar. */
export interface AppConfig {
  /** Prefijo de la API. En desarrollo es relativo y lo resuelve el proxy de Angular. */
  apiUrl: string;
  /** Cada cuánto se consulta el contador de notificaciones (ms). */
  notificationsPollMs: number;
  /** Sondeo del ticket recién creado mientras el agente lo clasifica: espera inicial, factor y tope. */
  ticketPoll: { initialMs: number; factor: number; maxMs: number; maxAttempts: number };
}

export const DEFAULT_APP_CONFIG: AppConfig = {
  apiUrl: typeof __MAIA_API_URL__ === 'string' ? __MAIA_API_URL__ : '/api',
  notificationsPollMs: 30_000,
  ticketPoll: { initialMs: 2_000, factor: 1.5, maxMs: 20_000, maxAttempts: 15 },
};

export const APP_CONFIG = new InjectionToken<AppConfig>('APP_CONFIG', {
  providedIn: 'root',
  factory: () => DEFAULT_APP_CONFIG,
});
