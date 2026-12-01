import { HttpParams, HttpResponse } from '@angular/common/http';
import { Page } from '@shared/domain/models';

export const TOTAL_COUNT_HEADER = 'X-Total-Count';

/** Convierte una respuesta paginada (arreglo + `X-Total-Count`) en `Page<T>`. */
export function toPage<T>(response: HttpResponse<T[]>): Page<T> {
  const items = response.body ?? [];
  const raw = response.headers.get(TOTAL_COUNT_HEADER);
  const header = raw === null || raw.trim() === '' ? NaN : Number(raw);
  return { items, total: Number.isFinite(header) && header >= 0 ? header : items.length };
}

type ParamValue = string | number | boolean | null | undefined;

/** Construye `HttpParams` omitiendo valores vacíos, null o undefined. */
export function toParams(values: Record<string, ParamValue>): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value === null || value === undefined || value === '') continue;
    params = params.set(key, String(value));
  }
  return params;
}
