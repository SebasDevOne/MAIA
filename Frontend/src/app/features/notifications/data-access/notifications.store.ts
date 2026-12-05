import { DestroyRef, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { SessionService } from '@core/auth/session.service';
import { AppError, toAppError } from '@core/http/app-error';
import { NotificationItem } from '@core/notifications/notification.models';
import { NotificationService } from '@core/notifications/notification.service';
import { Observable, Subscription } from 'rxjs';

@Injectable()
export class NotificationsStore {
  private readonly api = inject(NotificationService);
  private readonly session = inject(SessionService);
  private listSub?: Subscription;
  private actionSub?: Subscription;
  private userId = this.currentUserId();
  readonly size = 20;
  readonly items = signal<NotificationItem[]>([]);
  readonly total = signal(0);
  readonly page = signal(0);
  readonly unreadOnly = signal(false);
  readonly loading = signal(false);
  readonly loaded = signal(false);
  readonly error = signal<AppError | null>(null);
  readonly actionError = signal<AppError | null>(null);
  readonly busy = signal(false);

  constructor() {
    effect(() => {
      const id = this.currentUserId();
      untracked(() => {
        if (id === this.userId) return;
        this.userId = id;
        this.listSub?.unsubscribe();
        this.actionSub?.unsubscribe();
        this.items.set([]);
        this.total.set(0);
        this.page.set(0);
        this.loading.set(false);
        this.loaded.set(false);
        this.busy.set(false);
        this.error.set(null);
        this.actionError.set(null);
        if (id !== null) this.load(this.unreadOnly());
      });
    });
    inject(DestroyRef).onDestroy(() => {
      this.listSub?.unsubscribe();
      this.actionSub?.unsubscribe();
    });
  }

  load(unread = this.unreadOnly(), page = this.page()): void {
    const userId = this.currentUserId();
    if (userId === null) return;
    this.listSub?.unsubscribe();
    if (unread !== this.unreadOnly() || page !== this.page()) this.loaded.set(false);
    this.unreadOnly.set(unread);
    this.page.set(page);
    this.loading.set(true);
    this.error.set(null);
    this.listSub = this.api.list(unread, { page, size: this.size }).subscribe({
      next: (result) => {
        if (this.currentUserId() !== userId) return;
        if (result.items.length === 0 && page > 0) {
          const lastPage = Math.max(0, Math.ceil(result.total / this.size) - 1);
          if (lastPage < page) {
            this.load(unread, lastPage);
            return;
          }
        }
        this.items.set(result.items);
        this.total.set(result.total);
        this.loading.set(false);
        this.loaded.set(true);
      },
      error: (error: unknown) => {
        if (this.currentUserId() !== userId) return;
        this.error.set(toAppError(error));
        this.loading.set(false);
      },
    });
  }

  markRead(item: NotificationItem): void {
    if (item.read) return;
    this.mutate(this.api.markRead(item), () => {
      const unread = this.unreadOnly();
      this.items.update((items) =>
        unread
          ? items.filter((entry) => entry.id !== item.id)
          : items.map((entry) => (entry.id === item.id ? { ...entry, read: true } : entry)),
      );
      if (unread) this.total.update((total) => Math.max(0, total - 1));
      const page =
        unread && this.items().length === 0 && this.page() > 0 ? this.page() - 1 : this.page();
      this.load(unread, page);
    });
  }

  markAllRead(): void {
    this.mutate(this.api.markAllRead(), () => {
      const unread = this.unreadOnly();
      this.items.update((items) =>
        unread ? [] : items.map((entry) => ({ ...entry, read: true })),
      );
      if (unread) this.total.set(0);
      this.load(unread, unread ? 0 : this.page());
    });
  }

  private currentUserId(): number | null {
    return this.session.isAuthenticated() ? (this.session.profile()?.id ?? null) : null;
  }

  private mutate(request: Observable<void>, onSuccess: () => void): void {
    const id = this.currentUserId();
    if (id === null || this.busy() || this.loading()) return;
    this.busy.set(true);
    this.actionError.set(null);
    this.actionSub = request.subscribe({
      next: () => {
        if (this.currentUserId() !== id) return;
        this.busy.set(false);
        onSuccess();
      },
      error: (error: unknown) => {
        if (this.currentUserId() !== id) return;
        this.busy.set(false);
        this.actionError.set(toAppError(error));
      },
    });
  }
}
