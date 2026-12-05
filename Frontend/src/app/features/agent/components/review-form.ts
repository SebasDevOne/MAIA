import { ChangeDetectionStrategy, Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, ValidationErrors, ValidatorFn } from '@angular/forms';
import { CategoryOption, PriorityOption } from '@shared/domain/models';
import { priorityLabel } from '@shared/domain/labels';
import { ReviewRequest } from '../models/agent.models';

@Component({
  selector: 'app-review-form',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form
      [formGroup]="form"
      (ngSubmit)="submit()"
      novalidate
      class="border-line mt-3 space-y-3 border-t pt-3"
    >
      <h3 class="font-semibold">Revisar decisión</h3>
      <div>
        <label class="field-label" [for]="'review-action-' + decisionId()">Acción</label>
        <select class="input" [id]="'review-action-' + decisionId()" formControlName="action">
          <option value="CONFIRMED">Confirmar</option>
          <option value="CORRECTED">Corregir</option>
        </select>
      </div>
      @if (form.controls.action.value === 'CORRECTED') {
        <div>
          <label class="field-label" [for]="'review-category-' + decisionId()">Categoría</label>
          <select
            class="input"
            [id]="'review-category-' + decisionId()"
            formControlName="categoryId"
          >
            <option [ngValue]="null">Selecciona una categoría</option>
            @for (category of categories(); track category.id) {
              <option [ngValue]="category.id">{{ category.name }}</option>
            }
          </select>
        </div>
        <div>
          <label class="field-label" [for]="'review-priority-' + decisionId()">
            Prioridad {{ currentPriorityId() === null ? '(obligatoria)' : '(opcional)' }}
          </label>
          <select
            class="input"
            [id]="'review-priority-' + decisionId()"
            formControlName="priorityId"
          >
            <option [ngValue]="null">
              {{
                currentPriorityId() === null
                  ? 'Selecciona una prioridad'
                  : 'Conservar la prioridad actual'
              }}
            </option>
            @for (priority of priorities(); track priority.id) {
              <option [ngValue]="priority.id">{{ label(priority.name) }}</option>
            }
          </select>
        </div>
      }
      @if (submitted && form.errors; as errors) {
        <p class="text-danger text-sm" role="alert">
          @if (errors['unclassified']) {
            El ticket no tiene categoría y prioridad; debes corregirlo.
          }
          @if (errors['category']) {
            Selecciona una categoría activa.
          }
          @if (errors['priority']) {
            Selecciona una prioridad válida.
          }
        </p>
      }
      <button type="submit" class="btn btn-primary" [disabled]="busy()">
        {{ busy() ? 'Guardando…' : 'Guardar revisión' }}
      </button>
    </form>
  `,
})
export class ReviewForm {
  readonly decisionId = input.required<number>();
  readonly currentCategoryId = input<number | null>(null);
  readonly currentPriorityId = input<number | null>(null);
  readonly categories = input<CategoryOption[]>([]);
  readonly priorities = input<PriorityOption[]>([]);
  readonly busy = input(false);
  readonly review = output<ReviewRequest>();
  protected readonly label = priorityLabel;
  protected submitted = false;

  private readonly validate: ValidatorFn = (): ValidationErrors | null => {
    const { action, categoryId, priorityId } = this.form.getRawValue();
    if (action === 'CONFIRMED') {
      return this.currentCategoryId() === null || this.currentPriorityId() === null
        ? { unclassified: true }
        : null;
    }
    const errors: ValidationErrors = {};
    if (!this.categories().some((category) => category.id === categoryId))
      errors['category'] = true;
    if (
      (priorityId === null && this.currentPriorityId() === null) ||
      (priorityId !== null && !this.priorities().some((priority) => priority.id === priorityId))
    )
      errors['priority'] = true;
    return Object.keys(errors).length ? errors : null;
  };

  protected readonly form = inject(FormBuilder).group({
    action: inject(FormBuilder).nonNullable.control<'CONFIRMED' | 'CORRECTED'>('CONFIRMED'),
    categoryId: inject(FormBuilder).control<number | null>(null),
    priorityId: inject(FormBuilder).control<number | null>(null),
  });

  constructor() {
    this.form.addValidators(this.validate);
    effect(() => {
      this.currentCategoryId();
      this.currentPriorityId();
      this.categories();
      this.priorities();
      this.form.updateValueAndValidity({ emitEvent: false });
    });
  }

  protected submit(): void {
    if (this.busy()) return;
    this.submitted = true;
    this.form.updateValueAndValidity();
    if (this.form.invalid) return;
    const { action, categoryId, priorityId } = this.form.getRawValue();
    if (action === 'CONFIRMED') {
      this.review.emit({ action });
    } else if (categoryId !== null) {
      this.review.emit(
        priorityId === null ? { action, categoryId } : { action, categoryId, priorityId },
      );
    }
  }
}
