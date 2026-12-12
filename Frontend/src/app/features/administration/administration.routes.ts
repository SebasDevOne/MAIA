import { Routes } from '@angular/router';

/**
 * Rutas de Administración. Protegidas por rol en app.routes.ts; cada pantalla se carga en diferido.
 */
export const ADMINISTRATION_ROUTES: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./pages/administration-shell').then((m) => m.AdministrationShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'categorias' },
      {
        path: 'categorias',
        title: 'Categorías · Administración · MAIA',
        loadComponent: () => import('./pages/categories-page').then((m) => m.CategoriesPage),
      },
      {
        path: 'tipos-de-cliente',
        title: 'Tipos de cliente · Administración · MAIA',
        loadComponent: () =>
          import('./pages/customer-types-page').then((m) => m.CustomerTypesPage),
      },
      {
        path: 'clientes',
        title: 'Clientes · Administración · MAIA',
        loadComponent: () => import('./pages/customers-page').then((m) => m.CustomersPage),
      },
      {
        path: 'tecnicos',
        title: 'Técnicos · Administración · MAIA',
        loadComponent: () => import('./pages/technicians-page').then((m) => m.TechniciansPage),
      },
      {
        path: 'reglas-sla',
        title: 'Reglas SLA · Administración · MAIA',
        loadComponent: () => import('./pages/sla-rules-page').then((m) => m.SlaRulesPage),
      },
      {
        path: 'articulos',
        title: 'Artículos · Administración · MAIA',
        loadComponent: () => import('./pages/articles-page').then((m) => m.ArticlesPage),
      },
      {
        path: 'usuarios',
        title: 'Usuarios y roles · Administración · MAIA',
        loadComponent: () => import('./pages/users-page').then((m) => m.UsersPage),
      },
      {
        path: 'inactivos',
        title: 'Inactivos · Administración · MAIA',
        loadComponent: () => import('./pages/archived-page').then((m) => m.ArchivedPage),
      },
      { path: '**', redirectTo: 'categorias' },
    ],
  },
];
