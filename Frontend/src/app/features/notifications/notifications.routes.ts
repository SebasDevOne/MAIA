import { Routes } from '@angular/router';
import { NotificationsStore } from './data-access/notifications.store';

/**
 * Rutas de notificaciones. Exigen sesión en app.routes.ts.
 */
export const NOTIFICATION_ROUTES: Routes = [
  {
    path: '',
    title: 'Notificaciones · MAIA',
    providers: [NotificationsStore],
    loadComponent: () => import('./pages/notifications-page').then((m) => m.NotificationsPage),
  },
];
