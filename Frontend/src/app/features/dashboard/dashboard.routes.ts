import { Routes } from '@angular/router';

/**
 * Rutas de Indicadores. Protegidas por rol en app.routes.ts.
 * TODO: reemplazar la página provisional por las pantallas reales (ver docs/reparto.md).
 */
export const DASHBOARD_ROUTES: Routes = [
  {
    path: '',
    title: 'Indicadores · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];
