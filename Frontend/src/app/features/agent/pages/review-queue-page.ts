import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, OnInit } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { PendingReviewsStore } from '../data-access/pending-reviews.store';

@Component({
  selector: 'app-review-queue-page',
  imports: [
    RouterLink,
    DecimalPipe,
    Badge,
    PageHeader,
    Paginator,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Bandeja de revisión"
      subtitle="Decisiones pendientes, de la más antigua a la más reciente."
    >
      <button
        type="button"
        class="btn btn-secondary"
        (click)="list.reload()"
        [disabled]="list.loading()"
      >
        Actualizar
      </button>
    </app-page-header>
    @if (list.error(); as error) {
      <app-error-state [message]="error.message" (retry)="list.reload()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando revisiones…" />
    } @else if (list.items().length === 0) {
      <app-empty title="No hay decisiones pendientes" />
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Decisiones pendientes
          </caption>
          <thead>
            <tr>
              <th>Ticket</th>
              <th>Estado</th>
              <th>Decisión</th>
              <th>Confianza</th>
              <th>Fecha</th>
            </tr>
          </thead>
          <tbody>
            @for (decision of list.items(); track decision.id) {
              <tr>
                <td>
                  <a
                    class="text-primary underline"
                    [routerLink]="['/agente/tickets', decision.ticketId]"
                  >
                    {{ decision.ticketCode }} · {{ decision.ticketTitle }}
                  </a>
                </td>
                <td><app-badge kind="status" [value]="decision.ticketStatus" /></td>
                <td>{{ decision.type }}</td>
                <td>{{ decision.confidence * 100 | number: '1.0-1' }} %</td>
                <td>{{ decision.createdAt | dateTime }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-paginator
        [page]="list.page()"
        [size]="list.size"
        [total]="list.total()"
        (pageChange)="list.goTo($event)"
      />
    }
  `,
})
export class ReviewQueuePage implements OnInit {
  protected readonly list = inject(PendingReviewsStore).list;

  ngOnInit(): void {
    this.list.load(null);
  }
}
