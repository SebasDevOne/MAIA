import { DestroyRef, signal } from '@angular/core';
import { AppError, toAppError } from './app-error';
import { Page } from '@shared/domain/models';
import { Observable, Subscription } from 'rxjs';

/**
 * Estado de una lista paginada con signals: cargando, error, filas y total.
 * Una carga nueva cancela la anterior (no se mezclan respuestas viejas).
 */
export class PagedList<T, Q> {
  readonly items = signal<T[]>([]);
  readonly total = signal(0);
  readonly page = signal(0);
  readonly loading = signal(false);
  readonly error = signal<AppError | null>(null);
  readonly loaded = signal(false);

  private sub?: Subscription;
  private lastQuery?: Q;

  constructor(
    private readonly fetch: (query: Q, page: number, size: number) => Observable<Page<T>>,
    readonly size: number,
    destroyRef: DestroyRef,
  ) {
    destroyRef.onDestroy(() => this.sub?.unsubscribe());
  }

  load(query: Q, page = 0): void {
    this.lastQuery = query;
    this.page.set(page);
    this.loading.set(true);
    this.error.set(null);
    this.sub?.unsubscribe();
    this.sub = this.fetch(query, page, this.size).subscribe({
      next: (result) => {
        this.items.set(result.items);
        this.total.set(result.total);
        this.loading.set(false);
        this.loaded.set(true);
        // Si la página quedó fuera de rango (p. ej. tras filtrar), vuelve a la última válida.
        if (result.items.length === 0 && page > 0 && result.total > 0) {
          this.load(query, Math.max(0, Math.ceil(result.total / this.size) - 1));
        }
      },
      error: (e: unknown) => {
        this.error.set(toAppError(e));
        this.loading.set(false);
      },
    });
  }

  goTo(page: number): void {
    if (this.lastQuery !== undefined) this.load(this.lastQuery, page);
  }

  reload(): void {
    if (this.lastQuery !== undefined) this.load(this.lastQuery, this.page());
  }
}
