import { EMPTY_FILTER } from '../models/ticket.models';
import { filterFromParams, filterToParams, hasActiveFilters } from './ticket-filter-params';

describe('ticket filter params', () => {
  it('lee la URL y descarta valores desconocidos', () => {
    const { filter, page } = filterFromParams({
      estado: 'IN_PROGRESS',
      prioridad: 'URGENTE',
      categoria: '3',
      tecnico: '-1',
      enRiesgo: 'true',
      vencidos: 'si',
      q: '  TCK-000001  ',
      orden: 'due',
      pagina: '3',
    });
    expect(filter.status).toBe('IN_PROGRESS');
    expect(filter.priority).toBeNull();
    expect(filter.categoryId).toBe(3);
    expect(filter.technicianId).toBeNull();
    expect(filter.atRisk).toBe(true);
    expect(filter.breached).toBeNull();
    expect(filter.q).toBe('TCK-000001');
    expect(filter.sort).toBe('due');
    expect(page).toBe(2);
  });

  it('ida y vuelta conserva el filtro y la página', () => {
    const original = { ...EMPTY_FILTER, priority: 'HIGH' as const, unassigned: true, q: 'wifi' };
    const back = filterFromParams(
      Object.fromEntries(Object.entries(filterToParams(original, 4)).filter(([, v]) => v !== null)),
    );
    expect(back.filter).toEqual(original);
    expect(back.page).toBe(4);
  });

  it('hasActiveFilters ignora el orden', () => {
    expect(hasActiveFilters({ ...EMPTY_FILTER, sort: 'due' })).toBe(false);
    expect(hasActiveFilters({ ...EMPTY_FILTER, atRisk: true })).toBe(true);
  });
});
