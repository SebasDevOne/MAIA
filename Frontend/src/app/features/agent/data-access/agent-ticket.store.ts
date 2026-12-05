import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { AppError, toAppError } from '@core/http/app-error';
import { CatalogService } from '@shared/data-access/catalog.service';
import { CategoryOption, PriorityOption, TechnicianLoad } from '@shared/domain/models';
import { TicketDetail } from '@shared/domain/ticket-detail';
import { forkJoin, Observable, Subscription } from 'rxjs';
import { AgentDecision, ReviewRequest } from '../models/agent.models';
import { AgentService } from './agent.service';

@Injectable()
export class AgentTicketStore {
  private readonly api = inject(AgentService);
  private readonly catalog = inject(CatalogService);
  private readonly destroyRef = inject(DestroyRef);
  private loadSub?: Subscription;
  private mutationSub?: Subscription;
  private id: number | null = null;

  readonly ticket = signal<TicketDetail | null>(null);
  readonly decisions = signal<AgentDecision[]>([]);
  readonly categories = signal<CategoryOption[]>([]);
  readonly priorities = signal<PriorityOption[]>([]);
  readonly technicians = signal<TechnicianLoad[]>([]);
  readonly loading = signal(false);
  readonly error = signal<AppError | null>(null);
  readonly actionError = signal<AppError | null>(null);
  readonly success = signal<string | null>(null);
  readonly busy = signal(false);

  constructor() {
    this.destroyRef.onDestroy(() => {
      this.loadSub?.unsubscribe();
      this.mutationSub?.unsubscribe();
    });
  }

  open(id: number): void {
    this.loadSub?.unsubscribe();
    this.mutationSub?.unsubscribe();
    this.id = id;
    this.ticket.set(null);
    this.decisions.set([]);
    this.busy.set(false);
    this.actionError.set(null);
    this.success.set(null);
    this.reload();
  }

  reload(): void {
    const id = this.id;
    if (id === null) return;
    this.loadSub?.unsubscribe();
    this.loading.set(true);
    this.error.set(null);
    this.loadSub = forkJoin({
      ticket: this.api.ticket(id),
      decisions: this.api.decisions(id),
      categories: this.catalog.categories(),
      priorities: this.catalog.priorities(),
      technicians: this.catalog.technicians(),
    }).subscribe({
      next: (data) => {
        this.ticket.set(data.ticket);
        this.decisions.set(data.decisions);
        this.categories.set(data.categories);
        this.priorities.set(data.priorities);
        this.technicians.set(data.technicians);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.error.set(toAppError(error));
        this.loading.set(false);
      },
    });
  }

  review(decisionId: number, body: ReviewRequest): void {
    this.mutate(this.api.review(decisionId, body), 'La decisión fue revisada.');
  }

  assign(technicianId: number): void {
    if (this.id === null) return;
    this.mutate(this.api.assign(this.id, technicianId), 'La asignación fue guardada.');
  }

  private mutate(request: Observable<void>, message: string): void {
    if (this.busy() || this.loading()) return;
    this.busy.set(true);
    this.actionError.set(null);
    this.success.set(null);
    this.mutationSub = request.subscribe({
      next: () => {
        this.busy.set(false);
        this.success.set(message);
        this.reload();
      },
      error: (error: unknown) => {
        const normalized = toAppError(error);
        this.busy.set(false);
        this.actionError.set(normalized);
        if (normalized.status === 409) this.reload();
      },
    });
  }
}
