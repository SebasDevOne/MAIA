import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  Injector,
  OnInit,
  signal,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule } from '@angular/forms';
import { AppError } from '@core/http/app-error';
import { CatalogService } from '@shared/data-access/catalog.service';
import { priorityLabel } from '@shared/domain/labels';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { focusFirstInvalid } from '@shared/forms/server-errors';
import { firstError, numberRule } from '@shared/forms/validators';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { AdminList } from '../data-access/admin-list';
import { AdministrationApi } from '../data-access/administration.api';
import {
  focusOpenForm,
  showFormError,
  slaRuleValidator,
  toNumber,
} from '../forms/admin-validators';
import { SlaRule, SlaRuleValues } from '../models/admin.models';
import { formatMinutes } from '../util/format-minutes';

/**
 * Reglas SLA (HU-06): una por prioridad. No se eliminan (cada prioridad necesita la suya), por eso
 * no hay botón de eliminar: solo crear la que falte y editar.
 */
@Component({
  selector: 'app-sla-rules-page',
  imports: [
    ReactiveFormsModule,
    FieldError,
    Badge,
    Icon,
    PageHeader,
    Alert,
    Empty,
    ErrorState,
    Loading,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Reglas SLA"
      subtitle="Tiempos de respuesta y resolución por prioridad. El agente alerta y escala según los umbrales."
    >
      @if (editing() === null && missing().length > 0) {
        <button type="button" class="btn btn-primary" (click)="openNew()">
          <app-icon name="plus" [size]="14" /> Nueva regla
        </button>
      }
    </app-page-header>

    @if (list.notice(); as notice) {
      <app-alert [tone]="notice.tone" class="mb-3 block">{{ notice.text }}</app-alert>
    }
    @if (list.loaded() && missing().length > 0) {
      <app-alert tone="warning" class="mb-3 block">
        Hay prioridades sin regla SLA: {{ missingNames() }}. Sus tickets quedan sin plazos.
      </app-alert>
    }

    @if (editing(); as target) {
      <form
        data-autofocus
        class="panel mb-4 space-y-4 p-4"
        [formGroup]="form"
        (ngSubmit)="submit()"
        novalidate
        aria-labelledby="sla-form-title"
      >
        <h2 id="sla-form-title">
          @if (target === 'new') {
            Nueva regla SLA
          } @else {
            Editar regla de prioridad {{ label(target.priorityName) }}
          }
        </h2>
        @if (formError(); as message) {
          <app-alert tone="danger">{{ message }}</app-alert>
        }
        <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          @if (target === 'new') {
            <div>
              <label class="field-label" for="sla-priority">Prioridad</label>
              <select
                id="sla-priority"
                class="input"
                formControlName="priorityId"
                [attr.aria-invalid]="invalid(form.controls.priorityId)"
                aria-describedby="sla-priority-error"
              >
                <option [ngValue]="null">Selecciona una prioridad</option>
                @for (priority of missing(); track priority.id) {
                  <option [ngValue]="priority.id">{{ label(priority.name) }}</option>
                }
              </select>
              <app-field-error id="sla-priority-error" [control]="form.controls.priorityId" />
            </div>
          }
          @for (field of fields; track field.key) {
            <div>
              <label class="field-label" [for]="'sla-' + field.key">{{ field.label }}</label>
              <input
                class="input"
                type="number"
                step="1"
                [id]="'sla-' + field.key"
                [formControlName]="field.key"
                [attr.min]="field.min"
                [attr.max]="field.max"
                [attr.aria-invalid]="invalid(form.controls[field.key])"
                [attr.aria-describedby]="'sla-' + field.key + '-error'"
              />
              <app-field-error
                [id]="'sla-' + field.key + '-error'"
                [control]="form.controls[field.key]"
              />
            </div>
          }
        </div>
        @if (groupMessage(); as message) {
          <p class="text-danger text-sm" role="alert">{{ message }}</p>
        }
        <div class="flex justify-end gap-2">
          <button type="button" class="btn btn-secondary" (click)="close()">Cancelar</button>
          <button type="submit" class="btn btn-primary" [disabled]="list.busy()">
            {{ list.busy() ? 'Guardando…' : 'Guardar' }}
          </button>
        </div>
      </form>
    }

    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.load()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando reglas SLA…" />
    } @else if (list.items().length === 0) {
      <app-empty title="No hay reglas SLA" icon="clock" />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Reglas SLA por prioridad
          </caption>
          <thead>
            <tr>
              <th scope="col">Prioridad</th>
              <th scope="col">Respuesta</th>
              <th scope="col">Resolución</th>
              <th scope="col">Alerta</th>
              <th scope="col">Escalamiento</th>
              <th scope="col">Reasignaciones automáticas</th>
              <th scope="col"><span class="sr-only">Acciones</span></th>
            </tr>
          </thead>
          <tbody>
            @for (rule of list.items(); track rule.id) {
              <tr>
                <td><app-badge kind="priority" [value]="rule.priorityName" /></td>
                <td>{{ minutes(rule.responseMinutes) }}</td>
                <td>{{ minutes(rule.resolutionMinutes) }}</td>
                <td>{{ rule.alertThresholdPct }} %</td>
                <td>{{ rule.escalationThresholdPct }} %</td>
                <td>{{ rule.maxAutoReassignments }}</td>
                <td class="text-right">
                  <button
                    type="button"
                    class="btn btn-ghost"
                    [attr.aria-label]="'Editar regla de ' + label(rule.priorityName)"
                    (click)="openEdit(rule)"
                  >
                    Editar
                  </button>
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <p class="text-muted mt-2 text-xs">
        Los umbrales son el porcentaje del plazo consumido. Las reglas no se eliminan: cada
        prioridad necesita la suya.
      </p>
    }
  `,
})
export class SlaRulesPage implements OnInit {
  private readonly api = inject(AdministrationApi);
  private readonly catalog = inject(CatalogService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly injector = inject(Injector);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly list = new AdminList(() => this.api.slaRules(), this.destroyRef);
  protected readonly priorities = new AdminList(() => this.catalog.priorities(), this.destroyRef);
  protected readonly invalid = isInvalid;
  protected readonly label = priorityLabel;
  protected readonly minutes = formatMinutes;
  protected readonly editing = signal<SlaRule | 'new' | null>(null);
  protected readonly formError = signal<string | null>(null);

  /** Prioridades que todavía no tienen regla. */
  protected readonly missing = computed(() => {
    const used = new Set(this.list.items().map((r) => r.priorityId));
    return this.priorities.items().filter((p) => !used.has(p.id));
  });
  protected readonly missingNames = computed(() =>
    this.missing()
      .map((p) => priorityLabel(p.name))
      .join(', '),
  );

  protected readonly fields = [
    { key: 'responseMinutes', label: 'Respuesta (minutos)', min: 1, max: null },
    { key: 'resolutionMinutes', label: 'Resolución (minutos)', min: 1, max: null },
    { key: 'alertThresholdPct', label: 'Umbral de alerta (%)', min: 1, max: 100 },
    { key: 'escalationThresholdPct', label: 'Umbral de escalamiento (%)', min: 1, max: 100 },
    { key: 'maxAutoReassignments', label: 'Máx. reasignaciones automáticas', min: 0, max: null },
  ] as const;

  protected readonly form = new FormGroup(
    {
      priorityId: new FormControl<number | null>(null),
      responseMinutes: new FormControl<number | null>(null, {
        validators: numberRule('El tiempo de respuesta', { required: true, integer: true, min: 1 }),
      }),
      resolutionMinutes: new FormControl<number | null>(null, {
        validators: numberRule('El tiempo de resolución', {
          required: true,
          integer: true,
          min: 1,
        }),
      }),
      alertThresholdPct: new FormControl<number | null>(null, {
        validators: numberRule('El umbral de alerta', {
          required: true,
          integer: true,
          min: 1,
          max: 100,
        }),
      }),
      escalationThresholdPct: new FormControl<number | null>(null, {
        validators: numberRule('El umbral de escalamiento', {
          required: true,
          integer: true,
          min: 1,
          max: 100,
        }),
      }),
      maxAutoReassignments: new FormControl<number | null>(null, {
        validators: numberRule('El máximo de reasignaciones', {
          required: true,
          integer: true,
          min: 0,
        }),
      }),
    },
    { validators: slaRuleValidator() },
  );

  ngOnInit(): void {
    this.list.load();
    this.priorities.load();
  }

  /** Reglas cruzadas (resolución ≥ respuesta, alerta < escalamiento), tras tocar el formulario. */
  protected groupMessage(): string | null {
    return this.form.touched ? firstError(this.form.errors) : null;
  }

  protected openNew(): void {
    this.form.controls.priorityId.setValidators(
      numberRule('La prioridad', { required: true, integer: true, min: 1 }),
    );
    this.form.reset({
      priorityId: null,
      responseMinutes: 60,
      resolutionMinutes: 480,
      alertThresholdPct: 75,
      escalationThresholdPct: 90,
      maxAutoReassignments: 2,
    });
    this.open('new');
  }

  protected openEdit(rule: SlaRule): void {
    this.form.controls.priorityId.clearValidators();
    this.form.reset({
      priorityId: rule.priorityId,
      responseMinutes: rule.responseMinutes,
      resolutionMinutes: rule.resolutionMinutes,
      alertThresholdPct: rule.alertThresholdPct,
      escalationThresholdPct: rule.escalationThresholdPct,
      maxAutoReassignments: rule.maxAutoReassignments,
    });
    this.open(rule);
  }

  protected close(): void {
    this.editing.set(null);
    this.formError.set(null);
  }

  protected submit(): void {
    const editing = this.editing();
    if (editing === null || this.list.busy()) return;
    if (this.form.invalid) {
      focusFirstInvalid(this.form, this.host.nativeElement);
      return;
    }
    const value = this.form.getRawValue();
    const values: SlaRuleValues = {
      responseMinutes: toNumber(value.responseMinutes),
      resolutionMinutes: toNumber(value.resolutionMinutes),
      alertThresholdPct: toNumber(value.alertThresholdPct),
      escalationThresholdPct: toNumber(value.escalationThresholdPct),
      maxAutoReassignments: toNumber(value.maxAutoReassignments),
    };
    this.formError.set(null);
    const failed = (error: AppError) =>
      showFormError(this.form, error, this.formError);
    if (editing === 'new') {
      const priorityId = toNumber(value.priorityId);
      const name = this.priorities.items().find((p) => p.id === priorityId)?.name ?? null;
      this.list.run(this.api.createSlaRule({ priorityId, ...values }), {
        success: `Se creó la regla de prioridad ${priorityLabel(name)}.`,
        done: () => this.close(),
        failed,
      });
    } else {
      this.list.run(this.api.updateSlaRule(editing.id, values), {
        success: `Se guardó la regla de prioridad ${priorityLabel(editing.priorityName)}.`,
        done: () => this.close(),
        failed,
      });
    }
  }

  private open(target: SlaRule | 'new'): void {
    this.list.clearNotice();
    this.formError.set(null);
    this.editing.set(target);
    focusOpenForm(this.host.nativeElement, this.injector);
  }
}
