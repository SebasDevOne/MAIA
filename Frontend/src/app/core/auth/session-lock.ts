import { Injectable } from '@angular/core';

const LOCK_NAME = 'maia-session-refresh';

/**
 * Candado entre pestañas (Web Locks API) para que solo una pestaña a la vez renueve el refresh
 * token. Sin soporte del navegador, ejecuta directo: queda la protección de una sola renovación
 * en vuelo dentro de la pestaña.
 */
@Injectable({ providedIn: 'root' })
export class SessionLock {
  run<T>(task: () => Promise<T>): Promise<T> {
    const locks = typeof navigator !== 'undefined' ? navigator.locks : undefined;
    if (!locks?.request) return task();
    return locks.request(LOCK_NAME, { mode: 'exclusive' }, () => task()) as Promise<T>;
  }
}
