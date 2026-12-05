import { Routes } from '@angular/router';
import { DashboardStore } from './data-access/dashboard.store';

/**
 * Rutas de Indicadores. Protegidas por rol en app.routes.ts.
 */
export const DASHBOARD_ROUTES: Routes = [
  {
    path: '',
    title: 'Indicadores · MAIA',
    providers: [DashboardStore],
    loadComponent: () => import('./pages/dashboard-page').then((m) => m.DashboardPage),
  },
];
