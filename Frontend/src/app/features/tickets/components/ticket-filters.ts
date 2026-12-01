import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  output,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { PRIORITY_NAMES, PriorityName, TICKET_STATUSES, TicketStatus } from '@shared/domain/enums';
import { priorityLabel, statusLabel } from '@shared/domain/labels';
import { CategoryOption, TechnicianLoad } from '@shared/domain/models';
import { Icon } from '@shared/ui/icon';
import { debounceTime, distinctUntilChanged, map, merge } from 'rxjs';
import { EMPTY_FILTER, TicketFilter, TicketSort } from '../models/ticket.models';

/** Filtros, búsqueda y orden de la lista. Solo emite; la página decide qué hacer. */
@Component({
  selector: 'app-ticket-filters',
  imports: [ReactiveFormsModule, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <form [formGroup]="form" class="panel mb-3 space-y-3 p-3" role="search" (ngSubmit)="emitNow()">
      <div class="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <div class="sm:col-span-2">
          <label class="field-label" for="f-q">Buscar por título o código</label>
          <div class="relative">
            <span class="text-muted pointer-events-none absolute top-2 left-2.5">
              <app-icon name="search" [size]="14" />
            </span>
            <input
              id="f-q"
              type="search"
              class="input pl-8"
              formControlName="q"
              maxlength="120"
              placeholder="TCK-000123 o una palabra del título"
            />
          </div>
        </div>
        <div>
          <label class="field-label" for="f-status">Estado</label>
          <select id="f-status" class="input" formControlName="status">
            <option [ngValue]="null">Todos</option>
            @for (s of statuses; track s) {
              <option [ngValue]="s">{{ statusLabel(s) }}</option>
            }
          </select>
        </div>
        <div>
          <label class="field-label" for="f-priority">Prioridad</label>
          <select id="f-priority" class="input" formControlName="priority">
            <option [ngValue]="null">Todas</option>
            @for (p of priorities; track p) {
              <option [ngValue]="p">{{ priorityLabel(p) }}</option>
            }
          </select>
        </div>
        <div>
          <label class="field-label" for="f-category">Categoría</label>
          <select id="f-category" class="input" formControlName="categoryId">
            <option [ngValue]="null">Todas</option>
            @for (c of categories(); track c.id) {
              <option [ngValue]="c.id">{{ c.name }}</option>
            }
          </select>
        </div>
        @if (technicians(); as techs) {
          <div>
            <label class="field-label" for="f-tech">Técnico</label>
            <select id="f-tech" class="input" formControlName="technicianId">
              <option [ngValue]="null">Todos</option>
              @for (t of techs; track t.userId) {
                <option [ngValue]="t.userId">{{ t.fullName }}</option>
              }
            </select>
          </div>
        }
        <div>
          <label class="field-label" for="f-sort">Ordenar por</label>
          <select id="f-sort" class="input" formControlName="sort">
            <option [ngValue]="null">Predeterminado</option>
            <option ngValue="recent">Más recientes</option>
            <option ngValue="priority">Prioridad y vencimiento</option>
            <option ngValue="due">Vencimiento más cercano</option>
          </select>
        </div>
      </div>
      <fieldset class="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm">
        <legend class="sr-only">Mostrar solo</legend>
        @if (technicians()) {
          <label class="flex items-center gap-1.5">
            <input type="checkbox" formControlName="unassigned" /> Sin asignar
          </label>
        }
        <label class="flex items-center gap-1.5">
          <input type="checkbox" formControlName="requiresReview" /> Requieren revisión
        </label>
        <label class="flex items-center gap-1.5">
          <input type="checkbox" formControlName="atRisk" /> En riesgo de SLA
        </label>
        <label class="flex items-center gap-1.5">
          <input type="checkbox" formControlName="breached" /> SLA vencido
        </label>
        <button type="button" class="btn btn-ghost ml-auto" (click)="clear()">
          <app-icon name="x" [size]="14" /> Limpiar filtros
        </button>
      </fieldset>
    </form>
  `,
})
export class TicketFilters {
  readonly filter = input.required<TicketFilter>();
  readonly categories = input<CategoryOption[]>([]);
  /** null oculta el filtro por técnico (el técnico solo ve los suyos). */
  readonly technicians = input<TechnicianLoad[] | null>(null);
  readonly filterChange = output<TicketFilter>();

  protected readonly statuses = TICKET_STATUSES;
  protected readonly priorities = PRIORITY_NAMES;
  protected readonly statusLabel = statusLabel;
  protected readonly priorityLabel = priorityLabel;

  protected readonly form = inject(FormBuilder).group({
    q: [''],
    status: [null as TicketStatus | null],
    priority: [null as PriorityName | null],
    categoryId: [null as number | null],
    technicianId: [null as number | null],
    sort: [null as TicketSort | null],
    unassigned: [false],
    requiresReview: [false],
    atRisk: [false],
    breached: [false],
  });

  constructor() {
    // La URL manda: cuando cambia el filtro de entrada, se refleja sin volver a emitir.
    effect(() => {
      const f = this.filter();
      this.form.setValue(
        {
          q: f.q ?? '',
          status: f.status,
          priority: f.priority,
          categoryId: f.categoryId,
          technicianId: f.technicianId,
          sort: f.sort,
          unassigned: !!f.unassigned,
          requiresReview: !!f.requiresReview,
          atRisk: !!f.atRisk,
          breached: !!f.breached,
        },
        { emitEvent: false },
      );
    });

    const c = this.form.controls;
    const typed = c.q.valueChanges.pipe(debounceTime(350));
    const others = merge(
      ...[c.status, c.priority, c.categoryId, c.technicianId, c.sort].map((x) => x.valueChanges),
      ...[c.unassigned, c.requiresReview, c.atRisk, c.breached].map((x) => x.valueChanges),
    );
    merge(typed, others)
      .pipe(
        map(() => this.current()),
        distinctUntilChanged((a, b) => JSON.stringify(a) === JSON.stringify(b)),
        takeUntilDestroyed(inject(DestroyRef)),
      )
      .subscribe((f) => this.filterChange.emit(f));
  }

  protected emitNow(): void {
    this.filterChange.emit(this.current());
  }

  protected clear(): void {
    this.filterChange.emit({ ...EMPTY_FILTER, sort: this.filter().sort });
  }

  private current(): TicketFilter {
    const v = this.form.getRawValue();
    return {
      q: v.q?.trim() || null,
      status: v.status,
      priority: v.priority,
      categoryId: v.categoryId,
      technicianId: v.technicianId,
      sort: v.sort,
      unassigned: v.unassigned ? true : null,
      requiresReview: v.requiresReview ? true : null,
      atRisk: v.atRisk ? true : null,
      breached: v.breached ? true : null,
    };
  }
}
