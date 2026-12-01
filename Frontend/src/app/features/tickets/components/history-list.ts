import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { DateTimePipe } from '@shared/util/date-time';
import { TicketHistoryEntry } from '../models/ticket.models';

/** Historial de cambios de estado, del más antiguo al más reciente. */
@Component({
  selector: 'app-history-list',
  imports: [Badge, Icon, DateTimePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (entries().length === 0) {
      <p class="text-muted py-2 text-sm">Sin cambios de estado todavía.</p>
    } @else {
      <ol class="border-line ml-2 space-y-4 border-l pl-4">
        @for (h of entries(); track h.id) {
          <li class="relative">
            <span
              class="bg-primary absolute top-1.5 -left-[1.3rem] size-2 rounded-full"
              aria-hidden="true"
            ></span>
            <div class="flex flex-wrap items-center gap-1.5 text-sm">
              @if (h.fromStatus) {
                <app-badge kind="status" [value]="h.fromStatus" />
                <span class="sr-only">a</span>
                <app-icon name="chevron-right" [size]="12" />
              }
              <app-badge kind="status" [value]="h.toStatus" />
            </div>
            <p class="text-muted mt-1 text-xs">
              {{ h.createdAt | dateTime }} ·
              @if (h.byAgent) {
                <span class="inline-flex items-center gap-1"
                  ><app-icon name="sparkle" [size]="12" /> Agente MAIA</span
                >
              } @else {
                {{ h.changedByName ?? 'Sistema' }}
              }
            </p>
            @if (h.reason) {
              <p class="mt-1 text-sm break-words">{{ h.reason }}</p>
            }
          </li>
        }
      </ol>
    }
  `,
})
export class HistoryList {
  readonly entries = input<TicketHistoryEntry[]>([]);
}
