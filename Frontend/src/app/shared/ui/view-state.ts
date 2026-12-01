import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Icon, IconName } from './icon';

/** Estado "cargando" accesible (role=status). */
@Component({
  selector: 'app-loading',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div role="status" class="text-muted flex items-center gap-2 py-6 text-sm">
      <span
        class="border-line border-t-primary inline-block size-4 animate-spin rounded-full border-2"
        aria-hidden="true"
      ></span>
      {{ label() }}
    </div>
  `,
})
export class Loading {
  readonly label = input('Cargando…');
}

/** Estado vacío con mensaje y, opcionalmente, una acción proyectada. */
@Component({
  selector: 'app-empty',
  imports: [Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="text-muted flex flex-col items-center gap-2 py-10 text-center text-sm">
      <app-icon [name]="icon()" [size]="28" />
      <p class="text-text font-medium">{{ title() }}</p>
      @if (hint()) {
        <p>{{ hint() }}</p>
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
      class="border-danger bg-danger-soft text-danger flex flex-wrap items-center gap-3 rounded-md border px-3 py-2 text-sm"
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
      class="flex items-start gap-2 rounded-md border px-3 py-2 text-sm"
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
    info: 'border-info bg-info-soft text-info',
    success: 'border-success bg-success-soft text-success',
    warning: 'border-warning bg-warning-soft text-warning',
    danger: 'border-danger bg-danger-soft text-danger',
  };
  protected readonly icons: Record<string, IconName> = {
    info: 'help',
    success: 'check',
    warning: 'alert',
    danger: 'alert',
  };
}
