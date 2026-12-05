import { ChangeDetectionStrategy, Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { NotificationService } from '@core/notifications/notification.service';
import { notificationMeta } from '@shared/domain/labels';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Paginator } from '@shared/ui/paginator';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { NotificationsStore } from '../data-access/notifications.store';

@Component({
  selector: 'app-notifications-page',
  imports: [
    FormsModule,
    RouterLink,
    Badge,
    PageHeader,
    Paginator,
    Alert,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Notificaciones"
      subtitle="Asignaciones, escalamientos y alertas de SLA."
    >
      <button
        type="button"
        class="btn btn-secondary"
        (click)="refresh()"
        [disabled]="store.loading() || store.busy()"
      >
        Actualizar
      </button>
      <button
        type="button"
        class="btn btn-primary"
        (click)="store.markAllRead()"
        [disabled]="store.loading() || store.busy()"
      >
        Marcar todas como leídas
      </button>
    </app-page-header>
    @if (notifications.countError(); as error) {
      <app-error-state
        class="mb-3 block"
        [message]="'No se pudo actualizar el contador: ' + error.message"
        (retry)="notifications.refreshCount()"
      />
    }
    @if (store.actionError(); as error) {
      <app-alert tone="danger" class="mb-3 block">{{ error.message }}</app-alert>
    }
    @if (store.loading() && store.loaded()) {
      <app-loading label="Actualizando notificaciones…" />
    }
    <div class="mb-3">
      <label class="field-label" for="notification-filter">Mostrar</label>
      <select
        id="notification-filter"
        class="input w-56"
        [ngModel]="store.unreadOnly()"
        (ngModelChange)="store.load($event, 0)"
        [disabled]="store.busy()"
      >
        <option [ngValue]="false">Todas</option>
        <option [ngValue]="true">Solo no leídas</option>
      </select>
    </div>
    @if (store.error(); as error) {
      <app-error-state [message]="error.message" (retry)="store.load()" />
    } @else if (store.loading() && !store.loaded()) {
      <app-loading variant="block" label="Cargando notificaciones…" />
    } @else if (store.items().length === 0) {
      <app-empty
        [title]="
          store.unreadOnly() ? 'No tienes notificaciones sin leer' : 'No tienes notificaciones'
        "
      />
    } @else {
      <ul class="space-y-3" [attr.aria-busy]="store.loading() || store.busy()">
        @for (item of store.items(); track item.id) {
          <li class="panel p-4">
            <div class="flex flex-wrap items-center gap-2">
              <app-badge kind="custom" [custom]="meta(item.type)" />
              <span class="text-muted text-xs">{{ item.createdAt | dateTime }}</span>
              <span class="text-xs font-semibold">{{ item.read ? 'Leída' : 'No leída' }}</span>
            </div>
            <p class="mt-2 text-sm break-words whitespace-pre-line">{{ item.message }}</p>
            <div class="mt-3 flex flex-wrap gap-2">
              @if (item.ticketId !== null) {
                <a class="btn btn-secondary" [routerLink]="['/tickets', item.ticketId]"
                  >Ver ticket</a
                >
              }
              @if (!item.read) {
                <button
                  type="button"
                  class="btn btn-secondary"
                  (click)="store.markRead(item)"
                  [disabled]="store.busy() || store.loading()"
                  [attr.aria-label]="'Marcar como leída: ' + item.message"
                >
                  Marcar como leída
                </button>
              }
            </div>
          </li>
        }
      </ul>
      @if (!store.loading() && !store.busy()) {
        <app-paginator
          [page]="store.page()"
          [size]="store.size"
          [total]="store.total()"
          (pageChange)="store.load(store.unreadOnly(), $event)"
        />
      }
    }
  `,
})
export class NotificationsPage implements OnInit {
  protected readonly store = inject(NotificationsStore);
  protected readonly notifications = inject(NotificationService);
  protected readonly meta = notificationMeta;

  ngOnInit(): void {
    this.store.load(false, 0);
  }

  protected refresh(): void {
    this.store.load();
    this.notifications.refreshCount();
  }
}
