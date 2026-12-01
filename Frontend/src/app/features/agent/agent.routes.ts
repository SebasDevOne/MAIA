import { Routes } from '@angular/router';

/**
 * Rutas de Agente. Protegidas por rol en app.routes.ts.
 * TODO: reemplazar la página provisional por las pantallas reales (ver docs/reparto.md).
 */
export const AGENT_ROUTES: Routes = [
  {
    path: '**',
    title: 'Agente · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];
