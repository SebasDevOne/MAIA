import { Routes } from '@angular/router';

export const LOGIN_ROUTES: Routes = [
  {
    path: '',
    title: 'Iniciar sesión · MAIA',
    loadComponent: () => import('./pages/login-page').then((m) => m.LoginPage),
  },
];

export const REGISTER_ROUTES: Routes = [
  {
    path: '',
    title: 'Crear cuenta · MAIA',
    loadComponent: () => import('./pages/register-page').then((m) => m.RegisterPage),
  },
];
