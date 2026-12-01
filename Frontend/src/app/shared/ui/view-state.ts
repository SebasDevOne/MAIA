import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Icon, IconName } from './icon';

/**
 * Estado "cargando" accesible (role=status). `table` y `block` muestran un esqueleto con la forma
 * del contenido que viene, para que la página no salte al llegar los datos.
 */
@Component({
  selector: 'app-loading',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div role="status" class="animate-fade-in">
      <span class="sr-only">{{ label() }}</span>
      @switch (variant()) {
        @case ('table') {
          <div class="panel overflow-hidden" aria-hidden="true">
            <div class="bg-surface-alt border-line flex gap-4 border-b px-3 py-3">
              @for (c of cols; track c) {
                <div class="skeleton h-3 flex-1"></div>
              }
            </div>
            @for (r of rowList(); track r) {
              <div class="border-line flex gap-4 border-b px-3 py-3.5 last:border-b-0">
                @for (c of cols; track c) {
                  <div class="skeleton h-3 flex-1" [style.opacity]="1 - r * 0.08"></div>
                }
              </div>
            }
          </div>
        }
        @case ('block') {
          <div class="panel space-y-3 p-4" aria-hidden="true">
            <div class="skeleton h-4 w-1/3"></div>
            @for (r of rowList(); track r) {
              <div class="skeleton h-3" [style.width.%]="92 - r * 9"></div>
            }
          </div>
        }
        @default {
          <div class="text-muted flex items-center gap-2 py-6 text-sm" aria-hidden="true">
            <span
              class="border-line border-t-primary inline-block size-4 animate-spin rounded-full border-2"
            ></span>
            {{ label() }}
          </div>
        }
      }
    </div>
  `,
})
export class Loading {
  readonly label = input('Cargando…');
  readonly variant = input<'spinner' | 'table' | 'block'>('spinner');
  readonly rows = input(5);
  protected readonly cols = [0, 1, 2, 3, 4];
  protected rowList(): number[] {
    return Array.from({ length: this.rows() }, (_, i) => i);
  }
}

/** Estado vacío con mensaje y, opcionalmente, una acción proyectada. */
@Component({
  selector: 'app-empty',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="text-muted animate-page-in flex flex-col items-center gap-2 py-12 text-center text-sm"
    >
      <span
        class="bg-primary-soft text-primary mb-1 inline-flex size-14 items-center justify-center rounded-full"
      >
        <app-icon [name]="icon()" [size]="26" />
      </span>
      <p class="text-text text-base font-semibold">{{ title() }}</p>
      @if (hint()) {
        <p class="max-w-md">{{ hint() }}</p>
      }
      <ng-content />
    </div>
  `,
})
export class Empty {
  readonly title = input('No hay datos para mostrar');
  readonly hint = input<string | null>(null);
  readonly icon = input<IconName>('inbox');
}

/** Error con botón de reintento. Se anuncia a lectores de pantalla (role=alert). */
@Component({
  selector: 'app-error-state',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      role="alert"
      class="border-danger/40 bg-danger-soft text-danger animate-fade-in flex flex-wrap items-center gap-3 rounded-md border px-3 py-2.5 text-sm"
    >
      <app-icon name="alert" />
      <span class="flex-1">{{ message() }}</span>
      @if (retryable()) {
        <button type="button" class="btn btn-secondary" (click)="retry.emit()">
          <app-icon name="refresh" [size]="14" /> Reintentar
        </button>
      }
    </div>
  `,
})
export class ErrorState {
  readonly message = input.required<string>();
  readonly retryable = input(true);
  readonly retry = output();
}

/** Mensaje en línea (éxito, aviso, error). `polite` para avisos que no interrumpen. */
@Component({
  selector: 'app-alert',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      [attr.role]="tone() === 'danger' ? 'alert' : 'status'"
      class="animate-fade-in flex items-start gap-2 rounded-md border px-3 py-2.5 text-sm"
      [class]="classes[tone()]"
    >
      <app-icon [name]="icons[tone()]" />
      <div class="flex-1"><ng-content /></div>
    </div>
  `,
})
export class Alert {
  readonly tone = input<'info' | 'success' | 'warning' | 'danger'>('info');
  protected readonly classes = {
    info: 'border-info/30 bg-info-soft text-info',
    success: 'border-success/30 bg-success-soft text-success',
    warning: 'border-warning/30 bg-warning-soft text-warning',
    danger: 'border-danger/40 bg-danger-soft text-danger',
  };
  protected readonly icons: Record<string, IconName> = {
    info: 'help',
    success: 'check',
    warning: 'alert',
    danger: 'alert',
  };
}
