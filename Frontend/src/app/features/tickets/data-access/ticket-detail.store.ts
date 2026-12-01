import { DOCUMENT } from '@angular/common';
import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { AppError, toAppError } from '@core/http/app-error';
import { APP_CONFIG } from '@shared/util/app-config';
import { firstValueFrom, Observable, Subscription } from 'rxjs';
import {
  NewComment,
  PriorityChangeRequest,
  StatusChangeRequest,
  TicketComment,
  TicketDetail,
  TicketHistoryEntry,
  TicketSuggestion,
} from '../models/ticket.models';
import { TicketsApi } from './tickets.api';

/** Estado de una sección que se carga por separado (historial, comentarios, sugerencias). */
export class Section<T> {
  readonly data = signal<T | null>(null);
  readonly loading = signal(false);
  readonly error = signal<AppError | null>(null);
  private sub?: Subscription;

  load(source: Observable<T>): void {
    this.sub?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.sub = source.subscribe({
      next: (value) => {
        this.data.set(value);
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(toAppError(e));
        this.loading.set(false);
      },
    });
  }

  cancel(): void {
    this.sub?.unsubscribe();
  }
}

export type PollState = 'idle' | 'waiting' | 'paused' | 'gave-up';

/**
 * Estado del detalle de un ticket. Se provee en la ruta del detalle.
 *
 * Mientras el ticket siga en NEW (el agente lo clasifica de forma asíncrona) se consulta con espera
 * creciente y tope; se pausa con la pestaña oculta, se detiene al salir de NEW o de la vista y, tras
 * el máximo de intentos, avisa para actualizar a mano.
 */
@Injectable()
export class TicketDetailStore {
  private readonly api = inject(TicketsApi);
  private readonly config = inject(APP_CONFIG).ticketPoll;
  private readonly doc = inject(DOCUMENT);

  readonly ticket = signal<TicketDetail | null>(null);
  readonly loading = signal(false);
  readonly error = signal<AppError | null>(null);
  readonly history = new Section<TicketHistoryEntry[]>();
  readonly comments = new Section<TicketComment[]>();
  readonly suggestions = new Section<TicketSuggestion[]>();
  readonly pollState = signal<PollState>('idle');

  readonly actions = computed(() => this.ticket()?.actions ?? null);

  private id: number | null = null;
  private detailSub?: Subscription;
  private pollTimer: ReturnType<typeof setTimeout> | undefined;
  private pollAttempt = 0;

  constructor() {
    const onVisibility = () => this.onVisibilityChange();
    this.doc.addEventListener('visibilitychange', onVisibility);
    inject(DestroyRef).onDestroy(() => {
      this.doc.removeEventListener('visibilitychange', onVisibility);
      this.stopPolling();
      this.detailSub?.unsubscribe();
      this.history.cancel();
      this.comments.cancel();
      this.suggestions.cancel();
    });
  }

  /** Carga todo el ticket. Cada sección tiene su propio cargando/error. */
  open(id: number): void {
    this.id = id;
    this.ticket.set(null);
    this.stopPolling();
    this.pollAttempt = 0;
    this.reloadDetail(true);
  }

  reloadDetail(withSections = false): void {
    const id = this.id;
    if (id === null) return;
    this.loading.set(true);
    this.error.set(null);
    this.detailSub?.unsubscribe();
    this.detailSub = this.api.detail(id).subscribe({
      next: (ticket) => {
        this.setTicket(ticket, withSections);
        this.loading.set(false);
      },
      error: (e: unknown) => {
        this.error.set(toAppError(e));
        this.loading.set(false);
      },
    });
  }

  reloadHistory(): void {
    if (this.id !== null) this.history.load(this.api.history(this.id));
  }

  reloadComments(): void {
    if (this.id !== null) this.comments.load(this.api.comments(this.id));
  }

  reloadSuggestions(): void {
    if (this.id !== null) this.suggestions.load(this.api.suggestions(this.id));
  }

  /** Recarga a mano (también reinicia el sondeo si sigue en NEW). */
  refreshAll(): void {
    this.pollAttempt = 0;
    this.stopPolling();
    this.reloadDetail(true);
  }

  // ------------------------------------------------------------ acciones (devuelven el error, si hay)

  async changeStatus(body: StatusChangeRequest): Promise<AppError | null> {
    return this.mutate(async (id) => {
      const ticket = await firstValueFrom(this.api.changeStatus(id, body));
      this.setTicket(ticket, false);
      this.reloadHistory();
    });
  }

  async changePriority(body: PriorityChangeRequest): Promise<AppError | null> {
    return this.mutate(async (id) => {
      const ticket = await firstValueFrom(this.api.changePriority(id, body));
      this.setTicket(ticket, false);
      this.reloadHistory();
    });
  }

  async addComment(body: NewComment): Promise<AppError | null> {
    return this.mutate(async (id) => {
      const comment = await firstValueFrom(this.api.addComment(id, body));
      this.comments.data.update((list) => [...(list ?? []), comment]);
      // El primer comentario del técnico puede registrar la primera respuesta del SLA.
      this.reloadDetail(false);
    });
  }

  async generateSuggestions(): Promise<AppError | null> {
    return this.mutate(async (id) => {
      this.suggestions.data.set(await firstValueFrom(this.api.generateSuggestions(id)));
    });
  }

  async respondSuggestion(suggestionId: number, accepted: boolean): Promise<AppError | null> {
    return this.mutate(async (id) => {
      await firstValueFrom(this.api.respondSuggestion(id, suggestionId, accepted));
      this.suggestions.data.update((list) =>
        (list ?? []).map((s) => (s.id === suggestionId ? { ...s, accepted } : s)),
      );
    });
  }

  /** Ejecuta una acción; ante 409 recarga los datos (el estado cambió en el servidor). */
  private async mutate(task: (id: number) => Promise<void>): Promise<AppError | null> {
    const id = this.id;
    if (id === null) return null;
    try {
      await task(id);
      return null;
    } catch (e) {
      const err = toAppError(e);
      if (err.status === 409) this.refreshAll();
      return err;
    }
  }

  // ------------------------------------------------------------ interno

  private setTicket(ticket: TicketDetail, withSections: boolean): void {
    const previous = this.ticket();
    this.ticket.set(ticket);
    const statusChanged = previous !== null && previous.status !== ticket.status;
    if (withSections || statusChanged) {
      this.reloadHistory();
    }
    if (withSections) {
      this.reloadComments();
    }
    if (ticket.actions.canUseSuggestions && (withSections || this.suggestions.data() === null)) {
      this.reloadSuggestions();
    }
    this.schedulePoll(ticket);
  }

  private schedulePoll(ticket: TicketDetail): void {
    this.stopPolling();
    if (ticket.status !== 'NEW') {
      this.pollState.set('idle');
      return;
    }
    if (this.pollAttempt >= this.config.maxAttempts) {
      this.pollState.set('gave-up');
      return;
    }
    if (this.doc.visibilityState === 'hidden') {
      this.pollState.set('paused');
      return;
    }
    const delay = Math.min(
      this.config.maxMs,
      this.config.initialMs * this.config.factor ** this.pollAttempt,
    );
    this.pollAttempt++;
    this.pollState.set('waiting');
    this.pollTimer = setTimeout(() => this.reloadDetail(false), delay);
  }

  private stopPolling(): void {
    clearTimeout(this.pollTimer);
    this.pollTimer = undefined;
  }

  private onVisibilityChange(): void {
    const ticket = this.ticket();
    if (!ticket || ticket.status !== 'NEW') return;
    if (this.doc.visibilityState === 'hidden') {
      this.stopPolling();
      this.pollState.set('paused');
    } else if (this.pollState() === 'paused') {
      this.reloadDetail(false);
    }
  }
}
