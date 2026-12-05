import { DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  effect,
  inject,
  input,
  numberAttribute,
} from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Badge } from '@shared/ui/badge';
import { PageHeader } from '@shared/ui/page-header';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { DecisionPayload } from '../components/decision-payload';
import { ReviewForm } from '../components/review-form';
import { AgentTicketStore } from '../data-access/agent-ticket.store';

@Component({
  selector: 'app-agent-ticket-page',
  imports: [
    RouterLink,
    DecimalPipe,
    ReactiveFormsModule,
    Badge,
    PageHeader,
    Alert,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
    DecisionPayload,
    ReviewForm,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Expediente del agente"
      subtitle="Decisiones, revisión y asignación del ticket."
    >
      <a routerLink="/agente/bandeja" class="btn btn-secondary">Volver a la bandeja</a>
      <button
        type="button"
        class="btn btn-secondary"
        (click)="store.reload()"
        [disabled]="store.loading() || store.busy() || !validId()"
      >
        Actualizar
      </button>
    </app-page-header>
    @if (!validId()) {
      <app-error-state message="El identificador del ticket no es válido." [retryable]="false" />
    } @else if (store.error(); as error) {
      <app-error-state [message]="error.message" (retry)="store.reload()" />
    } @else if (store.loading() && !store.ticket()) {
      <app-loading variant="block" label="Cargando expediente…" />
    } @else if (store.ticket(); as ticket) {
      @if (store.actionError(); as error) {
        <app-alert tone="danger" class="mb-3 block">{{ error.message }}</app-alert>
      }
      @if (store.success(); as message) {
        <app-alert tone="success" class="mb-3 block">{{ message }}</app-alert>
      }
      <section class="panel mb-4 p-4" [attr.aria-busy]="store.loading()">
        <h2>{{ ticket.code }} · {{ ticket.title }}</h2>
        <p class="text-muted mt-2 text-sm whitespace-pre-line">{{ ticket.description }}</p>
        <div class="mt-2 flex flex-wrap gap-2">
          <app-badge kind="status" [value]="ticket.status" />
          <app-badge kind="priority" [value]="ticket.priority" />
          <span class="text-sm">Categoría: {{ ticket.categoryName ?? 'Sin clasificar' }}</span>
          <span class="text-sm">Técnico: {{ ticket.technician?.fullName ?? 'Sin asignar' }}</span>
        </div>
        <a
          [routerLink]="['/tickets', ticket.id]"
          class="text-primary mt-2 inline-block text-sm underline"
          >Ver detalle del ticket</a
        >
      </section>
      <section class="panel mb-4 p-4">
        <h2 class="mb-2">Asignación manual</h2>
        @if (ticket.actions.canAssign) {
          <form [formGroup]="assignmentForm" (ngSubmit)="assign()" class="space-y-3">
            <label class="field-label" for="agent-technician">Técnico</label>
            <select id="agent-technician" class="input" [formControl]="technician">
              <option [ngValue]="null">Selecciona un técnico</option>
              @for (tech of store.technicians(); track tech.userId) {
                <option
                  [ngValue]="tech.userId"
                  [disabled]="
                    !tech.available ||
                    tech.currentLoad >= tech.maxCapacity ||
                    tech.userId === ticket.technician?.id
                  "
                >
                  {{ tech.fullName }} · {{ tech.currentLoad }}/{{ tech.maxCapacity }}
                  {{
                    !tech.available
                      ? '· No disponible'
                      : tech.currentLoad >= tech.maxCapacity
                        ? '· Sin cupo'
                        : tech.userId === ticket.technician?.id
                          ? '· Asignado actualmente'
                          : ''
                  }}
                </option>
              }
            </select>
            @if (assignmentSubmitted && technician.invalid) {
              <p class="text-danger text-sm" role="alert">
                Selecciona un técnico disponible y con cupo.
              </p>
            }
            @if (store.technicians().length === 0) {
              <p class="text-muted text-sm">No hay técnicos activos.</p>
            }
            <button
              type="submit"
              class="btn btn-primary"
              [disabled]="store.busy() || store.loading()"
            >
              {{ ticket.technician ? 'Reasignar' : 'Asignar' }}
            </button>
          </form>
        } @else {
          <p class="text-muted text-sm">
            El ticket no admite asignación en su estado actual. Revisa las decisiones pendientes y
            su clasificación.
          </p>
        }
      </section>
      <h2 class="mb-3">Decisiones del agente</h2>
      @if (store.decisions().length === 0) {
        <app-empty title="Este ticket no tiene decisiones registradas" />
      } @else {
        <div class="space-y-4">
          @for (decision of store.decisions(); track decision.id) {
            <article class="panel p-4">
              <h3 class="font-semibold">{{ decision.type }} · {{ decision.reviewStatus }}</h3>
              <p class="text-muted mt-1 text-sm">
                {{ decision.createdAt | dateTime }} · Confianza:
                {{ decision.confidence * 100 | number: '1.0-1' }} %
              </p>
              <p class="mt-2 text-sm whitespace-pre-line break-words">
                {{ decision.justification }}
              </p>
              <app-decision-payload [decision]="decision" />
              @if (decision.reviewStatus === 'PENDING') {
                <app-review-form
                  [decisionId]="decision.id"
                  [currentCategoryId]="ticket.categoryId"
                  [currentPriorityId]="ticket.priorityId"
                  [categories]="store.categories()"
                  [priorities]="store.priorities()"
                  [busy]="store.busy() || store.loading()"
                  (review)="store.review(decision.id, $event)"
                />
              }
            </article>
          }
        </div>
      }
    }
  `,
})
export class AgentTicketPage {
  readonly id = input.required({ transform: numberAttribute });
  protected readonly store = inject(AgentTicketStore);
  protected readonly technician = new FormControl<number | null>(null, Validators.required);
  protected readonly assignmentForm = new FormGroup({ technician: this.technician });
  protected assignmentSubmitted = false;

  constructor() {
    effect(() => {
      const id = this.id();
      if (Number.isSafeInteger(id) && id > 0) {
        this.technician.reset();
        this.assignmentSubmitted = false;
        this.store.open(id);
      }
    });
  }

  protected validId(): boolean {
    return Number.isSafeInteger(this.id()) && this.id() > 0;
  }

  protected assign(): void {
    this.assignmentSubmitted = true;
    const id = this.technician.value;
    const ticket = this.store.ticket();
    const tech = this.store.technicians().find((item) => item.userId === id);
    if (
      !ticket?.actions.canAssign ||
      !tech ||
      !tech.available ||
      tech.currentLoad >= tech.maxCapacity ||
      tech.userId === ticket.technician?.id
    ) {
      this.technician.setErrors({ unavailable: true });
      return;
    }
    this.store.assign(tech.userId);
  }
}
