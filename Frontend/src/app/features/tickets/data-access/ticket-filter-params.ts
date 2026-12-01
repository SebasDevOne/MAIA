import { Params } from '@angular/router';
import { isTicketStatus, PRIORITY_NAMES, PriorityName } from '@shared/domain/enums';
import { EMPTY_FILTER, TicketFilter, TicketSort } from '../models/ticket.models';

/**
 * Los filtros de la lista viven en la URL (se pueden compartir y sobreviven a recargar).
 * Aquí se traducen entre query params y `TicketFilter`, descartando valores desconocidos.
 */
const SORTS: readonly TicketSort[] = ['recent', 'priority', 'due'];

function positiveInt(value: unknown): number | null {
  const n = Number(value);
  return Number.isInteger(n) && n > 0 ? n : null;
}

function flag(value: unknown): boolean | null {
  return value === true || value === 'true' ? true : null;
}

export function filterFromParams(params: Params): { filter: TicketFilter; page: number } {
  const status = params['estado'];
  const priority = params['prioridad'];
  const sort = params['orden'];
  const q = typeof params['q'] === 'string' ? params['q'].trim().slice(0, 120) : '';
  const page = Number(params['pagina']);
  return {
    filter: {
      ...EMPTY_FILTER,
      status: isTicketStatus(status) ? status : null,
      priority: (PRIORITY_NAMES as readonly string[]).includes(priority)
        ? (priority as PriorityName)
        : null,
      categoryId: positiveInt(params['categoria']),
      technicianId: positiveInt(params['tecnico']),
      unassigned: flag(params['sinAsignar']),
      requiresReview: flag(params['revision']),
      atRisk: flag(params['enRiesgo']),
      breached: flag(params['vencidos']),
      q: q || null,
      sort: SORTS.includes(sort) ? (sort as TicketSort) : null,
    },
    page: Number.isInteger(page) && page > 1 ? page - 1 : 0,
  };
}

/** Query params para la URL (los vacíos se envían como null para que el router los quite). */
export function filterToParams(filter: TicketFilter, page = 0): Params {
  return {
    estado: filter.status,
    prioridad: filter.priority,
    categoria: filter.categoryId,
    tecnico: filter.technicianId,
    sinAsignar: filter.unassigned || null,
    revision: filter.requiresReview || null,
    enRiesgo: filter.atRisk || null,
    vencidos: filter.breached || null,
    q: filter.q?.trim() || null,
    orden: filter.sort,
    pagina: page > 0 ? page + 1 : null,
  };
}

export function hasActiveFilters(filter: TicketFilter): boolean {
  return Object.entries(filter).some(([key, value]) => key !== 'sort' && value !== null);
}
