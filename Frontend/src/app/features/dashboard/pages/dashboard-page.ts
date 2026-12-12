import { ChangeDetectionStrategy, Component, computed, inject, OnInit } from '@angular/core';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DashboardStore } from '../data-access/dashboard.store';

@Component({
  selector: 'app-dashboard-page',
  imports: [Badge, PageHeader, Empty, ErrorState, Loading],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './dashboard-page.html',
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
