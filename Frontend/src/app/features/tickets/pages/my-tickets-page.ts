import { ChangeDetectionStrategy, Component, inject, OnInit, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { TICKET_STATUSES, TicketStatus } from '@shared/domain/enums';
import { statusLabel } from '@shared/domain/labels';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { MyTicketsStore } from '../data-access/my-tickets.store';

@Component({
  selector: 'app-my-tickets-page',
  imports: [
    FormsModule,
    RouterLink,
    PageHeader,
    Badge,
    Icon,
    Paginator,
    Loading,
    Empty,
    ErrorState,
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header title="Mis tickets" subtitle="Los incidentes que has reportado.">
      <a routerLink="/tickets/nuevo" class="btn btn-primary"
        ><app-icon name="plus" /> Nuevo ticket</a
      >
    </app-page-header>

    <div class="mb-3 flex flex-wrap items-end gap-3">
      <div>
        <label class="field-label" for="status">Estado</label>
        <select
          id="status"
          class="input w-56"
          [ngModel]="status()"
          (ngModelChange)="filter($event)"
        >
          <option [ngValue]="null">Todos</option>
          @for (s of statuses; track s) {
            <option [ngValue]="s">{{ label(s) }}</option>
          }
        </select>
      </div>
      <button
        type="button"
        class="btn btn-secondary"
        (click)="list.reload()"
        [disabled]="list.loading()"
      >
        <app-icon name="refresh" [size]="14" /> Actualizar
      </button>
    </div>

    @if (list.error(); as e) {
      <app-error-state [message]="e.message" (retry)="list.reload()" />
    } @else if (list.loading() && !list.loaded()) {
      <app-loading variant="table" label="Cargando tus tickets…" />
    } @else if (list.items().length === 0) {
      <app-empty
        title="No tienes tickets {{ status() ? 'con ese estado' : 'todavía' }}"
        hint="Cuando reportes un incidente lo verás aquí con su estado."
      >
        @if (!status()) {
          <a routerLink="/tickets/nuevo" class="btn btn-primary mt-2">Crear mi primer ticket</a>
        }
      </app-empty>
    } @else {
      <div class="panel overflow-x-auto" [attr.aria-busy]="list.loading()">
        <table class="data-table">
          <caption class="sr-only">
            Mis tickets
          </caption>
          <thead>
            <tr>
              <th scope="col">Código</th>
              <th scope="col">Título</th>
              <th scope="col">Estado</th>
              <th scope="col">Prioridad</th>
              <th scope="col">Creado</th>
              <th scope="col">Actualizado</th>
            </tr>
          </thead>
          <tbody>
            @for (t of list.items(); track t.id) {
              <tr>
                <td class="whitespace-nowrap">
                  <a [routerLink]="['/tickets', t.id]" class="text-primary font-medium underline">{{
                    t.code
                  }}</a>
                </td>
                <td class="min-w-48">{{ t.title }}</td>
                <td><app-badge kind="status" [value]="t.status" /></td>
                <td><app-badge kind="priority" [value]="t.priority" /></td>
                <td class="whitespace-nowrap">{{ t.createdAt | dateTime }}</td>
                <td class="whitespace-nowrap">{{ t.updatedAt | dateTime }}</td>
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
export class MyTicketsPage implements OnInit {
  protected readonly list = inject(MyTicketsStore).list;
  protected readonly statuses = TICKET_STATUSES;
  protected readonly status = signal<TicketStatus | null>(null);
  protected readonly label = statusLabel;

  ngOnInit(): void {
    this.list.load(null);
  }

  protected filter(status: TicketStatus | null): void {
    this.status.set(status);
    this.list.load(status);
  }
}
