import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { TicketStatus } from '@shared/domain/enums';
import { statusMeta } from '@shared/domain/labels';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { textRule } from '@shared/forms/validators';
import { Icon } from '@shared/ui/icon';
import { Alert } from '@shared/ui/view-state';
import { StatusChangeRequest } from '../models/ticket.models';

/** Texto del botón según el estado destino. */
const ACTION_LABEL: Partial<Record<TicketStatus, string>> = {
  IN_PROGRESS: 'Iniciar atención',
  RESOLVED: 'Marcar como resuelto',
  CLOSED: 'Cerrar ticket',
  REOPENED: 'Reabrir ticket',
};

/**
 * Botones de cambio de estado. Salen tal cual de `actions.statuses` del detalle: las reglas no se
 * repiten en el cliente. Resolver pide la solución (10 a 5000) y reabrir pide el motivo (hasta 250).
 */
@Component({
  selector: 'app-status-actions',
  imports: [ReactiveFormsModule, FieldError, Icon, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    @if (statuses().length) {
      <section class="panel p-4" aria-labelledby="status-title">
        <h2 id="status-title" class="mb-3">Cambiar estado</h2>
        @if (error(); as e) {
          <app-alert tone="danger" class="mb-3 block">{{ e }}</app-alert>
        }
        @if (selected(); as target) {
          <form [formGroup]="form" (ngSubmit)="confirm(target)" novalidate class="space-y-3">
            <p class="text-sm">
              Nuevo estado: <strong>{{ meta(target).label }}</strong>
            </p>
            @if (target === 'RESOLVED') {
              <div>
                <label class="field-label" for="solution">Solución aplicada</label>
                <textarea
                  id="solution"
                  rows="5"
                  class="input"
                  formControlName="solution"
                  [attr.aria-invalid]="invalid(form.controls.solution)"
                  aria-describedby="solution-help solution-error"
                ></textarea>
                <p id="solution-help" class="text-muted mt-1 text-xs">
                  Describe qué hiciste (mínimo 10 caracteres). El cliente la verá.
                </p>
                <app-field-error id="solution-error" [control]="form.controls.solution" />
              </div>
            }
            @if (target === 'REOPENED') {
              <div>
                <label class="field-label" for="reason">Motivo de la reapertura</label>
                <input
                  id="reason"
                  class="input"
                  formControlName="reason"
                  maxlength="250"
                  [attr.aria-invalid]="invalid(form.controls.reason)"
                  aria-describedby="reason-error"
                />
                <app-field-error id="reason-error" [control]="form.controls.reason" />
              </div>
            }
            <div class="flex flex-wrap gap-2">
              <button type="submit" class="btn btn-primary" [disabled]="busy()">
                {{ busy() ? 'Guardando…' : 'Confirmar' }}
              </button>
              <button type="button" class="btn btn-secondary" (click)="selected.set(null)">
                Cancelar
              </button>
            </div>
          </form>
        } @else {
          <div class="flex flex-wrap gap-2">
            @for (s of statuses(); track s) {
              <button
                type="button"
                class="btn btn-secondary"
                (click)="choose(s)"
                [disabled]="busy()"
              >
                <app-icon [name]="meta(s).icon" [size]="14" /> {{ label(s) }}
              </button>
            }
          </div>
        }
      </section>
    }
  `,
})
export class StatusActions {
  readonly statuses = input<TicketStatus[]>([]);
  readonly busy = input(false);
  readonly error = input<string | null>(null);
  /** Cambia cuando el padre confirma un cambio exitoso: limpia el formulario. */
  readonly doneKey = input(0);
  readonly changeStatus = output<StatusChangeRequest>();

  protected readonly selected = signal<TicketStatus | null>(null);
  protected readonly meta = statusMeta;
  protected readonly invalid = isInvalid;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    solution: ['', textRule('La solución', { required: true, min: 10, max: 5000, noNull: true })],
    reason: ['', textRule('El motivo', { required: true, max: 250, noNull: true })],
  });

  constructor() {
    effect(() => {
      this.doneKey();
      this.selected.set(null);
      this.form.reset();
    });
  }

  protected label(s: TicketStatus): string {
    return ACTION_LABEL[s] ?? `Pasar a ${statusMeta(s).label}`;
  }

  protected choose(status: TicketStatus): void {
    this.form.reset();
    this.selected.set(status);
  }

  protected confirm(status: TicketStatus): void {
    if (this.busy()) return;
    if (status === 'RESOLVED') {
      const c = this.form.controls.solution;
      c.markAsTouched();
      if (c.invalid) return;
      this.changeStatus.emit({ status, solution: c.value.trim() });
    } else if (status === 'REOPENED') {
      const c = this.form.controls.reason;
      c.markAsTouched();
      if (c.invalid) return;
      this.changeStatus.emit({ status, reason: c.value.trim() });
    } else {
      this.changeStatus.emit({ status });
    }
  }
}
