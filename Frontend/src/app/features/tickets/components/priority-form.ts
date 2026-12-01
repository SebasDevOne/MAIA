import { ChangeDetectionStrategy, Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { priorityLabel } from '@shared/domain/labels';
import { PriorityOption } from '@shared/domain/models';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { textRule } from '@shared/forms/validators';
import { Alert } from '@shared/ui/view-state';
import { PriorityChangeRequest } from '../models/ticket.models';

/** Cambio manual de prioridad (A y S). Las opciones salen de /catalog/priorities. */
@Component({
  selector: 'app-priority-form',
  imports: [ReactiveFormsModule, FieldError, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="panel p-4" aria-labelledby="priority-title">
      <h2 id="priority-title" class="mb-3">Cambiar prioridad</h2>
      @if (error(); as e) {
        <app-alert tone="danger" class="mb-3 block">{{ e }}</app-alert>
      }
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="space-y-3">
        <div>
          <label class="field-label" for="priorityId">Prioridad</label>
          <select id="priorityId" class="input" formControlName="priorityId">
            @for (p of priorities(); track p.id) {
              <option [ngValue]="p.id">{{ label(p.name) }}</option>
            }
          </select>
        </div>
        <div>
          <label class="field-label" for="priority-reason">Motivo (opcional)</label>
          <input
            id="priority-reason"
            class="input"
            formControlName="reason"
            maxlength="250"
            [attr.aria-invalid]="invalid(form.controls.reason)"
            aria-describedby="priority-reason-error"
          />
          <app-field-error id="priority-reason-error" [control]="form.controls.reason" />
        </div>
        <button
          type="submit"
          class="btn btn-primary"
          [disabled]="busy() || form.controls.priorityId.value === currentId()"
        >
          {{ busy() ? 'Guardando…' : 'Guardar prioridad' }}
        </button>
      </form>
    </section>
  `,
})
export class PriorityForm {
  readonly priorities = input<PriorityOption[]>([]);
  readonly currentId = input<number | null>(null);
  readonly busy = input(false);
  readonly error = input<string | null>(null);
  readonly changePriority = output<PriorityChangeRequest>();

  protected readonly label = priorityLabel;
  protected readonly invalid = isInvalid;
  protected readonly form = inject(FormBuilder).group({
    priorityId: [null as number | null, Validators.required],
    reason: ['', textRule('El motivo', { max: 250, noNull: true })],
  });

  constructor() {
    effect(() => {
      this.form.reset({
        priorityId: this.currentId() ?? this.priorities()[0]?.id ?? null,
        reason: '',
      });
    });
  }

  protected submit(): void {
    if (this.busy()) return;
    this.form.markAllAsTouched();
    const { priorityId, reason } = this.form.getRawValue();
    if (this.form.invalid || priorityId === null) return;
    const trimmed = reason?.trim();
    this.changePriority.emit(trimmed ? { priorityId, reason: trimmed } : { priorityId });
  }
}
