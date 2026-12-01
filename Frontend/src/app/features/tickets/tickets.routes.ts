import { Routes } from '@angular/router';
import { roleGuard } from '@core/auth/guards';
import { MyTicketsStore } from './data-access/my-tickets.store';
import { TicketDetailStore } from './data-access/ticket-detail.store';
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
    // Cualquier rol con acceso al ticket; el servidor responde 404 si es ajeno.
    path: ':id',
    title: 'Detalle del ticket · MAIA',
    providers: [TicketDetailStore],
    loadComponent: () => import('./pages/ticket-detail-page').then((m) => m.TicketDetailPage),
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
