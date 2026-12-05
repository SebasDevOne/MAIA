import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from '@core/auth/guards';
import { SessionService } from '@core/auth/session.service';
import { Shell } from '@core/layout/shell';

/**
 * Mapa de rutas. Cada funcionalidad se carga en diferido y `canMatch` impide descargar el código
 * de un rol ajeno. Los roles deben coincidir con los de core/layout/nav-items.ts.
 */
export const routes: Routes = [
  {
    path: 'ingresar',
    canMatch: [guestGuard],
    loadChildren: () => import('@features/auth/auth.routes').then((m) => m.LOGIN_ROUTES),
  },
  {
    path: 'registro',
    canMatch: [guestGuard],
    loadChildren: () => import('@features/auth/auth.routes').then((m) => m.REGISTER_ROUTES),
  },
  {
    path: '',
    component: Shell,
    canMatch: [authGuard],
    children: [
      { path: '', pathMatch: 'full', redirectTo: () => inject(SessionService).homePath() },
      {
        path: 'mis-tickets',
        canMatch: [roleGuard('CUSTOMER')],
        loadChildren: () =>
          import('@features/tickets/tickets.routes').then((m) => m.MY_TICKET_ROUTES),
      },
      {
        path: 'tickets',
        loadChildren: () => import('@features/tickets/tickets.routes').then((m) => m.TICKET_ROUTES),
      },
      {
        path: 'notificaciones',
        loadChildren: () =>
          import('@features/notifications/notifications.routes').then((m) => m.NOTIFICATION_ROUTES),
      },
      {
        path: 'indicadores',
        canMatch: [roleGuard('ADMIN', 'SUPERVISOR')],
        loadChildren: () =>
          import('@features/dashboard/dashboard.routes').then((m) => m.DASHBOARD_ROUTES),
      },
      {
        path: 'reports',
        canMatch: [roleGuard('ADMIN', 'SUPERVISOR')],
        children: [
          { path: '', pathMatch: 'full', redirectTo: '/indicadores' },
          { path: '**', redirectTo: '/indicadores' },
        ],
      },
      {
        path: 'agente',
        canMatch: [roleGuard('ADMIN')],
        loadChildren: () => import('@features/agent/agent.routes').then((m) => m.AGENT_ROUTES),
      },
      {
        path: 'administracion',
        canMatch: [roleGuard('ADMIN')],
        loadChildren: () =>
          import('@features/administration/administration.routes').then(
            (m) => m.ADMINISTRATION_ROUTES,
          ),
      },
      {
        path: 'sin-permiso',
        loadChildren: () => import('@features/home/home.routes').then((m) => m.FORBIDDEN_ROUTES),
      },
      {
        path: '**',
        loadChildren: () => import('@features/home/home.routes').then((m) => m.NOT_FOUND_ROUTES),
      },
    ],
  },
  // Sin sesión, cualquier otra ruta lleva a login (authGuard ya agrega returnUrl).
  { path: '**', redirectTo: 'ingresar' },
];
