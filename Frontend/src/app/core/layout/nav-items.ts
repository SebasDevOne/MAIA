import { RoleName } from '@shared/domain/enums';
import { IconName } from '@shared/ui/icon';

export interface NavItem {
  label: string;
  path: string;
  icon: IconName;
  roles: readonly RoleName[];
  /** Marca activo solo con la ruta exacta. */
  exact?: boolean;
}

const ALL: readonly RoleName[] = ['ADMIN', 'SUPERVISOR', 'TECHNICIAN', 'CUSTOMER'];

/**
 * Menú de la aplicación. Cada entrada declara los roles que la ven; deben coincidir con el
 * `roleGuard` de su ruta en app.routes.ts (el menú solo oculta; quien protege es el guard y, al
 * final, el servidor).
 */
export const NAV_ITEMS: readonly NavItem[] = [
  { label: 'Mis tickets', path: '/mis-tickets', icon: 'list', roles: ['CUSTOMER'] },
  { label: 'Nuevo ticket', path: '/tickets/nuevo', icon: 'plus', roles: ['CUSTOMER'] },
  {
    label: 'Tickets',
    path: '/tickets',
    icon: 'ticket',
    roles: ['ADMIN', 'SUPERVISOR', 'TECHNICIAN'],
    exact: true,
  },
  { label: 'Bandeja de revisión', path: '/agente/bandeja', icon: 'inbox', roles: ['ADMIN'] },
  { label: 'Indicadores', path: '/indicadores', icon: 'chart', roles: ['ADMIN', 'SUPERVISOR'] },
  { label: 'Notificaciones', path: '/notificaciones', icon: 'bell', roles: ALL },
  { label: 'Administración', path: '/administracion', icon: 'users', roles: ['ADMIN'] },
  { label: 'Ajustes del agente', path: '/agente/ajustes', icon: 'settings', roles: ['ADMIN'] },
];

export function navItemsFor(role: RoleName | null): NavItem[] {
  return role ? NAV_ITEMS.filter((item) => item.roles.includes(role)) : [];
}
