import { RoleName } from '@shared/domain/enums';

/**
 * Pantalla de inicio de cada rol (redirección de la raíz).
 * Si el tablero o la bandeja del agente pasan a ser la portada de A o S, se cambia solo aquí.
 */
export function homePathFor(role: RoleName | null): string {
  switch (role) {
    case 'CUSTOMER':
      return '/mis-tickets';
    case 'ADMIN':
    case 'SUPERVISOR':
    case 'TECHNICIAN':
      return '/tickets';
    default:
      return '/ingresar';
  }
}

/**
 * Solo se aceptan rutas internas para `returnUrl` (evita redirecciones abiertas a otros sitios).
 * Devuelve null si no es segura o si apunta a las pantallas de acceso.
 */
export function safeReturnUrl(value: string | null | undefined): string | null {
  if (!value || !value.startsWith('/') || value.startsWith('//') || value.startsWith('/\\')) {
    return null;
  }
  if (/^\/(ingresar|registro)(\/|\?|$)/.test(value)) return null;
  return value;
}
