import { Routes } from '@angular/router';
import { roleGuard } from '@core/auth/guards';
import { MyTicketsStore } from './data-access/my-tickets.store';
import { TicketListStore } from './data-access/ticket-list.store';

/** `/tickets/...` */
export const TICKET_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Tickets · MAIA',
    canMatch: [roleGuard('ADMIN', 'SUPERVISOR', 'TECHNICIAN')],
    providers: [TicketListStore],
    loadComponent: () => import('./pages/ticket-list-page').then((m) => m.TicketListPage),
  },
  {
    path: 'nuevo',
    title: 'Nuevo ticket · MAIA',
    canMatch: [roleGuard('CUSTOMER')],
    loadComponent: () => import('./pages/create-ticket-page').then((m) => m.CreateTicketPage),
  },
  {
    path: '**',
    title: 'Tickets · MAIA',
    loadComponent: () => import('./pages/placeholder-page').then((m) => m.PlaceholderPage),
  },
];

/** `/mis-tickets` (cliente). */
export const MY_TICKET_ROUTES: Routes = [
  {
    path: '',
    title: 'Mis tickets · MAIA',
    providers: [MyTicketsStore],
    loadComponent: () => import('./pages/my-tickets-page').then((m) => m.MyTicketsPage),
  },
];
