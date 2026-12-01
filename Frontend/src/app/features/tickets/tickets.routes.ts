import { Routes } from '@angular/router';

export const TICKET_ROUTES: Routes = [
  {
    path: '**',
    title: 'Tickets · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];

export const MY_TICKET_ROUTES = TICKET_ROUTES;
