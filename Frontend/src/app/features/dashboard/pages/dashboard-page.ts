import { ChangeDetectionStrategy, Component, computed, inject, OnInit } from '@angular/core';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DashboardStore } from '../data-access/dashboard.store';

@Component({
  selector: 'app-dashboard-page',
  imports: [Badge, PageHeader, Empty, ErrorState, Loading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header title="Indicadores" subtitle="Estado actual de la mesa de ayuda.">
      <button
        type="button"
        class="btn btn-secondary"
        (click)="store.load()"
        [disabled]="store.summaryLoading() || store.techniciansLoading()"
      >
        Actualizar
      </button>
    </app-page-header>

    <section aria-labelledby="summary-title" class="mb-6">
      <h2 id="summary-title" class="mb-3">Resumen</h2>
      @if (store.summaryLoading()) {
        <app-loading variant="block" label="Cargando indicadores…" />
      } @else if (store.summaryError(); as error) {
        <app-error-state [message]="error.message" (retry)="store.loadSummary()" />
      } @else if (store.summary(); as summary) {
        <div class="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          @for (metric of metrics(); track metric.label) {
            <article class="panel p-4">
              <h3 class="text-muted text-sm">{{ metric.label }}</h3>
              <p class="mt-1 text-2xl font-semibold">{{ metric.value }}</p>
            </article>
          }
        </div>
        @if (summary.totalTickets === 0) {
          <app-empty
            title="No hay tickets registrados"
            hint="Los indicadores se actualizarán cuando haya tickets."
          />
        } @else {
          <div class="mt-4 grid gap-4 md:grid-cols-2">
            <section class="panel overflow-x-auto p-4" aria-labelledby="status-title">
              <h3 id="status-title" class="mb-2">Tickets por estado</h3>
              @if (statuses().length === 0) {
                <p class="text-muted text-sm">No hay datos por estado.</p>
              } @else {
                <table class="data-table">
                  <caption class="sr-only">
                    Tickets por estado
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">Estado</th>
                      <th scope="col">Tickets</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (item of statuses(); track item[0]) {
                      <tr>
                        <td><app-badge kind="status" [value]="item[0]" /></td>
                        <td>{{ item[1] }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              }
            </section>
            <section class="panel overflow-x-auto p-4" aria-labelledby="priority-title">
              <h3 id="priority-title" class="mb-2">Tickets por prioridad</h3>
              <p class="text-muted text-xs">No incluye tickets sin prioridad.</p>
              @if (priorities().length === 0) {
                <p class="text-muted mt-2 text-sm">No hay datos por prioridad.</p>
              } @else {
                <table class="data-table">
                  <caption class="sr-only">
                    Tickets por prioridad
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">Prioridad</th>
                      <th scope="col">Tickets</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (item of priorities(); track item[0]) {
                      <tr>
                        <td><app-badge kind="priority" [value]="item[0]" /></td>
                        <td>{{ item[1] }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              }
            </section>
          </div>
        }
      }
    </section>

    <section aria-labelledby="technicians-title">
      <h2 id="technicians-title" class="mb-1">Carga de técnicos</h2>
      <p class="text-muted mb-3 text-sm">
        Asignaciones vigentes en estados no finales; pueden incluir tickets resueltos.
      </p>
      @if (store.techniciansLoading()) {
        <app-loading variant="table" label="Cargando técnicos…" />
      } @else if (store.techniciansError(); as error) {
        <app-error-state [message]="error.message" (retry)="store.loadTechnicians()" />
      } @else if (store.technicians(); as technicians) {
        @if (technicians.length === 0) {
          <app-empty title="No hay técnicos activos" />
        } @else {
          <div class="panel overflow-x-auto">
            <table class="data-table">
              <caption class="sr-only">
                Carga actual por técnico
              </caption>
              <thead>
                <tr>
                  <th scope="col">Técnico</th>
                  <th scope="col">Nivel</th>
                  <th scope="col">Carga actual</th>
                  <th scope="col">Capacidad</th>
                  <th scope="col">Disponibilidad</th>
                </tr>
              </thead>
              <tbody>
                @for (tech of technicians; track tech.userId) {
                  <tr>
                    <td>{{ tech.fullName }}</td>
                    <td>{{ tech.supportLevel }}</td>
                    <td>{{ tech.currentLoad }}</td>
                    <td>{{ tech.maxCapacity }}</td>
                    <td>{{ tech.available ? 'Disponible' : 'No disponible' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      }
    </section>
  `,
})
export class DashboardPage implements OnInit {
  protected readonly store = inject(DashboardStore);
  protected readonly statuses = computed(() =>
    Object.entries(this.store.summary()?.byStatus ?? {}),
  );
  protected readonly priorities = computed(() =>
    Object.entries(this.store.summary()?.byPriority ?? {}),
  );
  protected readonly metrics = computed(() => {
    const summary = this.store.summary();
    if (!summary) return [];
    return [
      { label: 'Tickets totales', value: summary.totalTickets },
      { label: 'Tickets abiertos', value: summary.openTickets },
      { label: 'En riesgo de SLA', value: summary.atRisk },
      { label: 'SLA incumplidos', value: summary.breached },
      { label: 'Abiertos sin asignar', value: summary.unassignedOpen },
      { label: 'Revisiones pendientes', value: summary.pendingReviews },
      { label: 'Sugerencias aceptadas', value: summary.suggestionsAccepted },
      { label: 'Sugerencias rechazadas', value: summary.suggestionsRejected },
    ];
  });

  ngOnInit(): void {
    this.store.load();
  }
}
