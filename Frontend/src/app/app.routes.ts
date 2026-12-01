import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { guestGuard } from '@core/auth/guards';
import { SessionService } from '@core/auth/session.service';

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
  { path: '', pathMatch: 'full', redirectTo: () => inject(SessionService).homePath() },
  { path: '**', redirectTo: '' },
];
