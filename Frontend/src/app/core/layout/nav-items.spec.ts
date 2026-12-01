import { navItemsFor } from './nav-items';

describe('navItemsFor', () => {
  const paths = (role: Parameters<typeof navItemsFor>[0]) => navItemsFor(role).map((i) => i.path);

  it('el cliente solo ve sus tickets, crear y notificaciones', () => {
    expect(paths('CUSTOMER')).toEqual(['/mis-tickets', '/tickets/nuevo', '/notificaciones']);
  });

  it('el técnico no ve indicadores, agente ni administración', () => {
    expect(paths('TECHNICIAN')).toEqual(['/tickets', '/notificaciones']);
  });

  it('el supervisor ve indicadores pero no el agente ni administración', () => {
    expect(paths('SUPERVISOR')).toEqual(['/tickets', '/indicadores', '/notificaciones']);
  });

  it('el admin ve todo menos lo del cliente', () => {
    const admin = paths('ADMIN');
    expect(admin).toContain('/agente/bandeja');
    expect(admin).toContain('/administracion');
    expect(admin).not.toContain('/mis-tickets');
  });

  it('sin rol no hay menú', () => {
    expect(navItemsFor(null)).toEqual([]);
  });
});
