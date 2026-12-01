import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Encabezado de página: título, subtítulo y acciones proyectadas a la derecha. */
@Component({
  selector: 'app-page-header',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <header class="mb-4 flex flex-wrap items-end justify-between gap-3">
      <div>
        <h1>{{ title() }}</h1>
        @if (subtitle()) {
          <p class="text-muted mt-0.5 text-sm">{{ subtitle() }}</p>
        }
      </div>
      <div class="flex flex-wrap items-center gap-2"><ng-content /></div>
    </header>
  `,
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly subtitle = input<string | null>(null);
}
