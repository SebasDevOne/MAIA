import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Icon } from '@shared/ui/icon';
import { DateTimePipe, RelativeTimePipe } from '@shared/util/date-time';
import { TicketSla } from '../models/ticket.models';

/** Compromisos de SLA del ticket: respuesta, resolución y su estado. */
@Component({
  selector: 'app-sla-panel',
  imports: [Icon, DateTimePipe, RelativeTimePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block' },
  template: `
    <section class="panel p-4" aria-labelledby="sla-title">
      <h2 id="sla-title" class="mb-3 flex items-center gap-2"><app-icon name="clock" /> SLA</h2>
      @if (sla(); as s) {
        @if (s.breached) {
          <p
            class="bg-danger-soft text-danger mb-3 flex items-center gap-2 rounded-md px-2 py-1.5 text-sm font-medium"
          >
            <app-icon name="alert" /> SLA vencido
          </p>
        } @else if (s.atRisk) {
          <p
            class="bg-warning-soft text-warning mb-3 flex items-center gap-2 rounded-md px-2 py-1.5 text-sm font-medium"
          >
            <app-icon name="clock" /> En riesgo de incumplir el SLA
          </p>
        }
        <dl class="grid grid-cols-[auto_1fr] gap-x-3 gap-y-2 text-sm">
          <dt class="text-muted">Primera respuesta</dt>
          <dd>
            @if (s.firstResponseAt) {
              <span class="text-success inline-flex items-center gap-1">
                <app-icon name="check" [size]="12" /> {{ s.firstResponseAt | dateTime }}
              </span>
            } @else if (s.responseDueAt) {
              Antes de {{ s.responseDueAt | dateTime }}
              <span class="text-muted">({{ s.responseDueAt | relativeTime }})</span>
            } @else {
              <span class="text-muted">Sin definir</span>
            }
          </dd>
          <dt class="text-muted">Resolución</dt>
          <dd>
            @if (resolvedAt()) {
              <span class="text-success inline-flex items-center gap-1">
                <app-icon name="check" [size]="12" /> {{ resolvedAt() | dateTime }}
              </span>
            } @else if (s.resolutionDueAt) {
              Antes de {{ s.resolutionDueAt | dateTime }}
              <span class="text-muted">({{ s.resolutionDueAt | relativeTime }})</span>
            } @else {
              <span class="text-muted">Sin definir</span>
            }
          </dd>
        </dl>
      } @else {
        <p class="text-muted text-sm">
          El SLA se fija cuando el agente clasifica el ticket y le asigna una prioridad.
        </p>
      }
    </section>
  `,
})
export class SlaPanel {
  readonly sla = input<TicketSla | null>(null);
  readonly resolvedAt = input<string | null>(null);
}
