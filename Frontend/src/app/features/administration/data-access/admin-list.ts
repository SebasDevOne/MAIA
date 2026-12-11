import { DestroyRef, signal } from '@angular/core';
import { AppError, toAppError } from '@core/http/app-error';
import { Observable, Subscription } from 'rxjs';

export interface Notice {
  tone: 'success' | 'danger';
  text: string;
}

export interface RunOptions<R> {
  /** Mensaje de éxito que se muestra arriba de la lista. */
  success: string;
  /** Se llama con la respuesta antes de recargar la lista. */
  done?: (result: R) => void;
  /**
   * Maneja el error (por ejemplo, errores de campo de un formulario). Si no se pasa, el mensaje se
   * muestra arriba de la lista. Un 409 siempre recarga la lista, porque el estado cambió.
   */
  failed?: (error: AppError) => void;
}

/**
 * Estado de una lista de administración sin paginar: cargar, guardar y desactivar con signals.
 * Una carga nueva cancela la anterior y solo hay una operación de escritura a la vez.
 */
export class AdminList<T> {
  readonly items = signal<T[]>([]);
  readonly loading = signal(false);
  readonly loaded = signal(false);
  readonly error = signal<AppError | null>(null);
  readonly busy = signal(false);
  readonly notice = signal<Notice | null>(null);

  private loadSub?: Subscription;
  private runSub?: Subscription;

  constructor(
    private readonly fetch: () => Observable<T[]>,
    destroyRef: DestroyRef,
  ) {
    destroyRef.onDestroy(() => {
      this.loadSub?.unsubscribe();
      this.runSub?.unsubscribe();
    });
  }

  load(): void {
    this.loadSub?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.loadSub = this.fetch().subscribe({
      next: (items) => {
        this.items.set(items);
        this.loading.set(false);
        this.loaded.set(true);
      },
      error: (e: unknown) => {
        this.error.set(toAppError(e));
        this.loading.set(false);
      },
    });
  }

  /** Ejecuta una escritura, muestra el resultado y recarga la lista. */
  run<R>(operation: Observable<R>, options: RunOptions<R>): void {
    if (this.busy()) return;
    this.busy.set(true);
    this.notice.set(null);
    this.runSub = operation.subscribe({
      next: (result) => {
        this.busy.set(false);
        options.done?.(result);
        this.notice.set({ tone: 'success', text: options.success });
        this.load();
      },
      error: (e: unknown) => {
        this.busy.set(false);
        const error = toAppError(e);
        if (options.failed) options.failed(error);
        else this.notice.set({ tone: 'danger', text: error.message });
        if (error.status === 409) this.load();
      },
    });
  }

  clearNotice(): void {
    this.notice.set(null);
  }
}
