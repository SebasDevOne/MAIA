import { Routes } from '@angular/router';

/**
 * Rutas de Administración. Protegidas por rol en app.routes.ts.
 * TODO: reemplazar la página provisional por las pantallas reales (ver docs/reparto.md).
 */
export const ADMINISTRATION_ROUTES: Routes = [
  {
    path: '**',
    title: 'Administración · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];
