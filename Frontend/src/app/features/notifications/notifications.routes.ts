import { Routes } from '@angular/router';

/**
 * Rutas de Notificaciones. Protegidas por rol en app.routes.ts.
 * TODO: reemplazar la página provisional por las pantallas reales (ver docs/reparto.md).
 */
export const NOTIFICATION_ROUTES: Routes = [
  {
    path: '',
    title: 'Notificaciones · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];
