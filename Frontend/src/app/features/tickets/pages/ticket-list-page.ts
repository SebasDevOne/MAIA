import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { CatalogService } from '@shared/data-access/catalog.service';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe, RelativeTimePipe } from '@shared/util/date-time';
import { catchError, map, of } from 'rxjs';
import { TicketFilters } from '../components/ticket-filters';
import {
  filterFromParams,
  filterToParams,
  hasActiveFilters,
} from '../data-access/ticket-filter-params';
import { TicketListStore } from '../data-access/ticket-list.store';
import { EMPTY_FILTER, TicketFilter, TicketSummary } from '../models/ticket.models';

const MANUALLY_ASSIGNABLE_STATUSES: ReadonlySet<TicketSummary['status']> = new Set([
  'IN_TRIAGE',
  'ASSIGNED',
  'IN_PROGRESS',
  'ESCALATED',
  'REOPENED',
]);

export function canManuallyAssign(ticket: TicketSummary): boolean {
  return (
    MANUALLY_ASSIGNABLE_STATUSES.has(ticket.status) &&
    !ticket.requiresReview &&
    ticket.categoryId !== null &&
    ticket.priority !== null
  );
}

@Component({
  selector: 'app-ticket-list-page',
  imports: [
    RouterLink,
    PageHeader,
    TicketFilters,
    Badge,
    Icon,
    Paginator,
    Loading,
    Empty,
    ErrorState,
    DateTimePipe,
    RelativeTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header [title]="title()" [subtitle]="subtitle()">
      <button
        type="button"
        class="btn btn-secondary"
        (click)="list.reload()"
        [disabled]="list.loading()"
      >
        <app-icon name="refresh" [size]="14" /> Actualizar
      </button>
    </app-page-header>

    <app-ticket-filters
      [filter]="query().filter"
      [categories]="categories()"
      [technicians]="technicians()"
      (filterChange)="apply($event)"
    />

    @if (list.error(); as e) {
      <app-error-state [message]="e.message" (retry)="list.reload()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" [rows]="8" label="Cargando tickets…" />
    } @else if (list.items().length === 0) {
      <app-empty
        [title]="filtered() ? 'Ningún ticket coincide con los filtros' : 'No hay tickets'"
        [hint]="filtered() ? 'Prueba quitando algún filtro.' : emptyHint()"
      >
        @if (filtered()) {
          <button type="button" class="btn btn-secondary mt-2" (click)="apply(empty)">
            Limpiar filtros
          </button>
        }
      </app-empty>
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Tickets
          </caption>
          <thead>
            <tr>
              <th scope="col">Código</th>
              <th scope="col">Título</th>
              <th scope="col">Estado</th>
              <th scope="col">Prioridad</th>
              <th scope="col">Categoría</th>
              <th scope="col">Solicitante</th>
              @if (!isTechnician()) {
                <th scope="col">Técnico</th>
              }
              @if (isAdmin()) {
                <th scope="col">Acciones</th>
              }
              <th scope="col">Vence</th>
            </tr>
          </thead>
          <tbody>
            @for (t of list.items(); track t.id) {
              <tr>
                <td class="whitespace-nowrap">
                  <a [routerLink]="['/tickets', t.id]" class="text-primary font-medium underline">
                    {{ t.code }}
                  </a>
                </td>
                <td class="min-w-48">
                  {{ t.title }}
                  @if (t.requiresReview) {
                    <span class="text-warning mt-0.5 flex items-center gap-1 text-xs">
                      <app-icon name="eye" [size]="12" /> Requiere revisión
                    </span>
                  }
                </td>
                <td><app-badge kind="status" [value]="t.status" /></td>
                <td><app-badge kind="priority" [value]="t.priority" /></td>
                <td>{{ t.categoryName ?? 'Sin clasificar' }}</td>
                <td>{{ t.requesterName }}</td>
                @if (!isTechnician()) {
                  <td>
                    @if (t.technicianName) {
                      {{ t.technicianName }}
                    } @else {
                      <span class="text-muted">Sin asignar</span>
                    }
                  </td>
                }
                @if (isAdmin()) {
                  <td class="whitespace-nowrap">
                    @if (t.requiresReview) {
                      <a
                        [routerLink]="['/agente/tickets', t.id]"
                        class="btn btn-ghost"
                        [attr.aria-label]="'Revisar ' + t.code"
                      >
                        Revisar
                      </a>
                    } @else if (isManuallyAssignable(t)) {
                      <a
                        [routerLink]="['/agente/tickets', t.id]"
                        class="btn btn-ghost"
                        [attr.aria-label]="'Asignar técnico a ' + t.code"
                      >
                        Asignar
                      </a>
                    } @else {
                      <span class="text-muted">—</span>
                    }
                  </td>
                }
                <td class="whitespace-nowrap">
                  @if (t.resolutionDueAt) {
                    <span [title]="t.resolutionDueAt | dateTime">{{
                      t.resolutionDueAt | relativeTime
                    }}</span>
                  } @else {
                    <span class="text-muted">—</span>
                  }
                  @if (t.breached) {
                    <span class="text-danger flex items-center gap-1 text-xs font-medium">
                      <app-icon name="alert" [size]="12" /> SLA vencido
                    </span>
                  } @else if (t.atRisk) {
                    <span class="text-warning flex items-center gap-1 text-xs font-medium">
                      <app-icon name="clock" [size]="12" /> En riesgo
                    </span>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-paginator
        [page]="list.page()"
        [size]="list.size"
        [total]="list.total()"
        (pageChange)="goTo($event)"
      />
    }
  `,
})
export class TicketListPage {
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly catalog = inject(CatalogService);
  private readonly session = inject(SessionService);
  protected readonly list = inject(TicketListStore).list;
  protected readonly empty = EMPTY_FILTER;

  protected readonly isAdmin = computed(() => this.session.role() === 'ADMIN');
  protected readonly isManuallyAssignable = canManuallyAssign;
  protected readonly isTechnician = computed(() => this.session.role() === 'TECHNICIAN');
  protected readonly title = computed(() =>
    this.isTechnician() ? 'Mis tickets asignados' : 'Tickets',
  );
  protected readonly subtitle = computed(() =>
    this.isTechnician()
      ? 'Los que tienes a cargo, ordenados por prioridad y vencimiento.'
      : 'Todos los tickets de la mesa de ayuda.',
  );
  protected readonly emptyHint = computed(() =>
    this.isTechnician() ? 'Cuando el agente te asigne un ticket aparecerá aquí.' : null,
  );

  protected readonly query = toSignal(this.route.queryParams.pipe(map(filterFromParams)), {
    initialValue: { filter: EMPTY_FILTER, page: 0 },
  });
  protected readonly filtered = computed(() => hasActiveFilters(this.query().filter));

  protected readonly categories = toSignal(
    this.catalog.categories().pipe(catchError(() => of([]))),
    { initialValue: [] },
  );
  /** Solo A y S filtran por técnico (los datos salen de /reports/technicians). */
  protected readonly technicians = toSignal(
    this.isTechnician() ? of(null) : this.catalog.technicians().pipe(catchError(() => of([]))),
    { initialValue: null },
  );

  constructor() {
    this.route.queryParams
      .pipe(map(filterFromParams), takeUntilDestroyed())
      .subscribe(({ filter, page }) => this.list.load(filter, page));
  }

  protected apply(filter: TicketFilter): void {
    void this.router.navigate([], { queryParams: filterToParams(filter, 0) });
  }

  protected goTo(page: number): void {
    void this.router.navigate([], {
      queryParams: filterToParams(this.query().filter, page),
    });
  }
}
