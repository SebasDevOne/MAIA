import { Routes } from '@angular/router';
import { PendingReviewsStore } from './data-access/pending-reviews.store';
import { AgentTicketStore } from './data-access/agent-ticket.store';

/**
 * Rutas de Agente. Protegidas por rol en app.routes.ts.
 */
export const AGENT_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    redirectTo: 'bandeja',
  },
  {
    path: 'bandeja',
    title: 'Bandeja de revisión · MAIA',
    providers: [PendingReviewsStore],
    loadComponent: () => import('./pages/review-queue-page').then((m) => m.ReviewQueuePage),
  },
  {
    path: 'tickets/:id',
    title: 'Expediente del agente · MAIA',
    providers: [AgentTicketStore],
    loadComponent: () => import('./pages/agent-ticket-page').then((m) => m.AgentTicketPage),
  },
  {
    path: 'ajustes',
    title: 'Ajustes del agente · MAIA',
    loadComponent: () => import('./pages/agent-settings-page').then((m) => m.AgentSettingsPage),
  },
];
