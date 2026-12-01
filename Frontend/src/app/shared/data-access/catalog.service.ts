import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { CategoryOption, PriorityOption, TechnicianLoad } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { Observable, shareReplay, tap } from 'rxjs';

/**
 * Catálogos de solo lectura que usan varias funcionalidades. Se cachean mientras dura la sesión;
 * `clear()` los olvida para volver a pedirlos (por ejemplo, tras crear una categoría en administración).
 */
@Injectable({ providedIn: 'root' })
export class CatalogService {
  private readonly http = inject(HttpClient);
  private readonly api = inject(APP_CONFIG).apiUrl;

  private categories$?: Observable<CategoryOption[]>;
  private priorities$?: Observable<PriorityOption[]>;

  /** `GET /catalog/categories`: solo activas, ordenadas por nombre. */
  categories(): Observable<CategoryOption[]> {
    this.categories$ ??= this.http
      .get<CategoryOption[]>(`${this.api}/catalog/categories`)
      .pipe(
        tap({ error: () => (this.categories$ = undefined) }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    return this.categories$;
  }

  /** `GET /catalog/priorities`: de menor a mayor nivel. */
  priorities(): Observable<PriorityOption[]> {
    this.priorities$ ??= this.http
      .get<PriorityOption[]>(`${this.api}/catalog/priorities`)
      .pipe(
        tap({ error: () => (this.priorities$ = undefined) }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    return this.priorities$;
  }

  /** `GET /reports/technicians` (A y S): técnicos con su carga. No se cachea: cambia a menudo. */
  technicians(): Observable<TechnicianLoad[]> {
    return this.http.get<TechnicianLoad[]>(`${this.api}/reports/technicians`);
  }

  /** Olvida la caché (al cerrar sesión o tras cambiar catálogos). */
  clear(): void {
    this.categories$ = undefined;
    this.priorities$ = undefined;
  }
}
