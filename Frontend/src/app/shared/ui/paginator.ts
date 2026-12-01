import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { Icon } from './icon';

/** Paginador para listas con `X-Total-Count`. `page` empieza en 0. */
@Component({
  selector: 'app-paginator',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <nav
      class="text-muted flex flex-wrap items-center justify-between gap-2 py-2 text-sm"
      aria-label="Paginación"
    >
      <span>{{ rangeText() }}</span>
      <div class="flex items-center gap-1">
        <button
          type="button"
          class="btn btn-secondary"
          [disabled]="page() === 0"
          (click)="pageChange.emit(page() - 1)"
          aria-label="Página anterior"
        >
          <app-icon name="chevron-left" />
        </button>
        <span class="px-2" aria-live="polite">Página {{ page() + 1 }} de {{ pages() }}</span>
        <button
          type="button"
          class="btn btn-secondary"
          [disabled]="page() + 1 >= pages()"
          (click)="pageChange.emit(page() + 1)"
          aria-label="Página siguiente"
        >
          <app-icon name="chevron-right" />
        </button>
      </div>
    </nav>
  `,
})
export class Paginator {
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly total = input.required<number>();
  readonly pageChange = output<number>();

  protected readonly pages = computed(() => Math.max(1, Math.ceil(this.total() / this.size())));
  protected readonly rangeText = computed(() => {
    const total = this.total();
    if (total === 0) return 'Sin resultados';
    const from = this.page() * this.size() + 1;
    const to = Math.min(total, from + this.size() - 1);
    return `${from}–${to} de ${total}`;
  });
}
