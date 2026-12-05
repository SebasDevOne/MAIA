import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { DestroyRef, effect, inject, Injectable, signal, untracked } from '@angular/core';
import { SessionService } from '@core/auth/session.service';
import { AppError, toAppError } from '@core/http/app-error';
import { Page, PageRequest } from '@shared/domain/models';
import { APP_CONFIG } from '@shared/util/app-config';
import { toPage, toParams } from '@shared/util/http';
import { map, Observable, Subscription, tap } from 'rxjs';
import { NotificationItem, UnreadCount } from './notification.models';

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly session = inject(SessionService);
  private readonly doc = inject(DOCUMENT);
  private readonly config = inject(APP_CONFIG);
  private readonly base = `${this.config.apiUrl}/notifications`;
  private timer?: ReturnType<typeof setInterval>;
  private countSub?: Subscription;
  private activeUserId: number | null = null;
  private readonly count = signal<number | null>(null);
  private readonly countFailure = signal<AppError | null>(null);

  readonly unreadCount = this.count.asReadonly();
  readonly countError = this.countFailure.asReadonly();

  constructor() {
    const onVisibility = () => {
      if (this.doc.visibilityState !== 'visible') this.stopPolling();
      else this.startPolling();
    };
    this.doc.addEventListener('visibilitychange', onVisibility);

    effect(() => {
      const authenticated = this.session.isAuthenticated();
      const id = authenticated ? (this.session.profile()?.id ?? null) : null;
      untracked(() => {
        if (id !== this.activeUserId) {
          this.stopPolling();
          this.activeUserId = id;
          this.count.set(null);
          this.countFailure.set(null);
        }
        if (id === null) this.stopPolling();
        else this.startPolling();
      });
    });

    inject(DestroyRef).onDestroy(() => {
      this.doc.removeEventListener('visibilitychange', onVisibility);
      this.stopPolling();
    });
  }

  list(unread: boolean, page: PageRequest): Observable<Page<NotificationItem>> {
    return this.http
      .get<NotificationItem[]>(this.base, {
        params: toParams({ unread, page: page.page, size: page.size }),
        observe: 'response',
      })
      .pipe(map(toPage));
  }

  markRead(notification: NotificationItem): Observable<void> {
    const userId = this.session.profile()?.id ?? null;
    return this.http.put<void>(`${this.base}/${notification.id}/read`, null).pipe(
      tap(() => {
        if (!this.isCurrentUser(userId)) return;
        this.countSub?.unsubscribe();
        if (!notification.read) {
          this.count.update((value) => (value === null ? null : Math.max(0, value - 1)));
        }
        this.refreshCount();
      }),
    );
  }

  markAllRead(): Observable<void> {
    const userId = this.session.profile()?.id ?? null;
    return this.http.put<void>(`${this.base}/read-all`, null).pipe(
      tap(() => {
        if (!this.isCurrentUser(userId)) return;
        this.countSub?.unsubscribe();
        this.count.set(0);
        this.refreshCount();
      }),
    );
  }

  refreshCount(): void {
    const userId = this.activeUserId;
    if (!this.isCurrentUser(userId) || this.doc.visibilityState !== 'visible') return;
    this.countSub?.unsubscribe();
    this.countSub = this.http.get<UnreadCount>(`${this.base}/unread-count`).subscribe({
      next: (result) => {
        if (!this.isCurrentUser(userId) || this.doc.visibilityState !== 'visible') return;
        this.count.set(result.unread);
        this.countFailure.set(null);
      },
      error: (error: unknown) => {
        if (this.isCurrentUser(userId) && this.doc.visibilityState === 'visible') {
          this.countFailure.set(toAppError(error));
        }
      },
    });
  }

  private isCurrentUser(id: number | null): boolean {
    return id !== null && this.session.isAuthenticated() && this.session.profile()?.id === id;
  }

  private startPolling(): void {
    if (
      this.timer !== undefined ||
      !this.isCurrentUser(this.activeUserId) ||
      this.doc.visibilityState !== 'visible'
    )
      return;
    this.refreshCount();
    this.timer = setInterval(() => {
      if (!this.isCurrentUser(this.activeUserId) || this.doc.visibilityState !== 'visible') {
        this.stopPolling();
        return;
      }
      this.refreshCount();
    }, this.config.notificationsPollMs);
  }

  private stopPolling(): void {
    clearInterval(this.timer);
    this.timer = undefined;
    this.countSub?.unsubscribe();
    this.countSub = undefined;
  }
}
