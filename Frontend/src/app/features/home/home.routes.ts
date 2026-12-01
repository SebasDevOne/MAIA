import { Routes } from '@angular/router';

export const FORBIDDEN_ROUTES: Routes = [
  {
    path: '',
    title: 'Sin permiso · MAIA',
    loadComponent: () => import('./pages/status-pages').then((m) => m.ForbiddenPage),
  },
];

export const NOT_FOUND_ROUTES: Routes = [
  {
    path: '',
    title: 'No encontrado · MAIA',
    loadComponent: () => import('./pages/status-pages').then((m) => m.NotFoundPage),
  },
];
