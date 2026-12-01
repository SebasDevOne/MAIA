import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  numberAttribute,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { CatalogService } from '@shared/data-access/catalog.service';
import { Badge } from '@shared/ui/badge';
import { Icon } from '@shared/ui/icon';
import { Alert, Empty, ErrorState, Loading } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { catchError, of } from 'rxjs';
import { CommentThread } from '../components/comment-thread';
import { HistoryList } from '../components/history-list';
import { PriorityForm } from '../components/priority-form';
import { SlaPanel } from '../components/sla-panel';
import { StatusActions } from '../components/status-actions';
import { SuggestionsPanel } from '../components/suggestions-panel';
import { TicketDetailStore } from '../data-access/ticket-detail.store';
import { NewComment, PriorityChangeRequest, StatusChangeRequest } from '../models/ticket.models';

type Busy = 'status' | 'priority' | 'comment' | 'suggestions' | null;

@Component({
  selector: 'app-ticket-detail-page',
  imports: [
    RouterLink,
    Badge,
    Icon,
    Alert,
    Empty,
    ErrorState,
    Loading,
    DateTimePipe,
    SlaPanel,
    StatusActions,
    PriorityForm,
    CommentThread,
    HistoryList,
    SuggestionsPanel,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <a
      [routerLink]="backLink()"
      class="text-muted mb-3 inline-flex items-center gap-1 text-sm hover:underline"
    >
      <app-icon name="arrow-left" [size]="14" /> {{ backLabel() }}
    </a>

    @if (store.ticket(); as t) {
      <header class="mb-4">
        <p class="text-muted text-sm">{{ t.code }}</p>
        <h1 class="break-words">{{ t.title }}</h1>
        <div class="mt-2 flex flex-wrap items-center gap-2">
          <app-badge kind="status" [value]="t.status" />
          <app-badge kind="priority" [value]="t.priority" />
          @if (t.requiresReview) {
            <span class="text-warning inline-flex items-center gap-1 text-xs font-medium">
              <app-icon name="eye" [size]="12" /> En revisión del administrador
            </span>
          }
          <button
            type="button"
            class="btn btn-ghost ml-auto"
            (click)="store.refreshAll()"
            [disabled]="store.loading()"
          >
            <app-icon name="refresh" [size]="14" /> Actualizar
          </button>
        </div>
      </header>

      @if (created() && t.status !== 'NEW') {
        <app-alert tone="success" class="mb-4 block">
          Tu ticket fue creado y el agente ya lo clasificó. Te avisaremos de su avance aquí.
        </app-alert>
      }
      @if (t.status === 'NEW') {
        <div class="mb-4">
          @switch (store.pollState()) {
            @case ('gave-up') {
              <app-alert tone="warning">
                El agente aún no termina de clasificar el ticket. Puede tardar unos minutos si el
                servicio de IA está lento: usa “Actualizar” para consultarlo de nuevo.
              </app-alert>
            }
            @case ('paused') {
              <app-alert tone="info"
                >La consulta automática se pausó mientras la pestaña está oculta.</app-alert
              >
            }
            @default {
              <app-alert tone="info">
                <span class="inline-flex items-center gap-2">
                  <span
                    class="border-line border-t-info inline-block size-3 animate-spin rounded-full border-2"
                    aria-hidden="true"
                  ></span>
                  {{ created() ? 'Ticket creado.' : '' }} El agente de MAIA lo está clasificando y
                  asignando; esta página se actualiza sola.
                </span>
              </app-alert>
            }
          }
        </div>
      }
      @if (store.error(); as e) {
        <app-error-state class="mb-4 block" [message]="e.message" (retry)="store.refreshAll()" />
      }

      <div class="grid gap-4 lg:grid-cols-[minmax(0,1fr)_20rem]">
        <div class="min-w-0 space-y-4">
          <section class="panel p-4" aria-labelledby="desc-title">
            <h2 id="desc-title" class="mb-2">Descripción</h2>
            <p class="text-sm break-words whitespace-pre-line">{{ t.description }}</p>
            @if (t.solution) {
              <div class="border-success bg-success-soft mt-4 rounded-md border p-3">
                <h3 class="text-success mb-1 flex items-center gap-1 text-sm font-semibold">
                  <app-icon name="check" [size]="14" /> Solución
                </h3>
                <p class="text-sm break-words whitespace-pre-line">{{ t.solution }}</p>
              </div>
            }
          </section>

          @if (t.actions.canUseSuggestions) {
            <section class="panel p-4" aria-labelledby="sug-title">
              <h2 id="sug-title" class="mb-2">Sugerencias de solución</h2>
              @if (store.suggestions.error(); as e) {
                <app-error-state [message]="e.message" (retry)="store.reloadSuggestions()" />
              } @else if (store.suggestions.loading() && !store.suggestions.data()) {
                <app-loading label="Cargando sugerencias…" />
              } @else {
                <app-suggestions-panel
                  [suggestions]="store.suggestions.data() ?? []"
                  [busy]="busy() === 'suggestions'"
                  [error]="errors()['suggestions'] ?? null"
                  (generate)="generateSuggestions()"
                  (respond)="respondSuggestion($event.id, $event.accepted)"
                />
              }
            </section>
          }

          <section class="panel p-4" aria-labelledby="comments-title">
            <h2 id="comments-title" class="mb-3">Comentarios</h2>
            @if (store.comments.error(); as e) {
              <app-error-state [message]="e.message" (retry)="store.reloadComments()" />
            } @else if (store.comments.loading() && !store.comments.data()) {
              <app-loading label="Cargando comentarios…" />
            } @else {
              <app-comment-thread
                [comments]="store.comments.data() ?? []"
                [canComment]="t.actions.canComment"
                [canCommentInternally]="t.actions.canCommentInternally"
                [busy]="busy() === 'comment'"
                [error]="errors()['comment'] ?? null"
                [sentKey]="sent()['comment'] ?? 0"
                (send)="addComment($event)"
              />
            }
          </section>

          <section class="panel p-4" aria-labelledby="history-title">
            <h2 id="history-title" class="mb-3">Historial</h2>
            @if (store.history.error(); as e) {
              <app-error-state [message]="e.message" (retry)="store.reloadHistory()" />
            } @else if (store.history.loading() && !store.history.data()) {
              <app-loading label="Cargando historial…" />
            } @else {
              <app-history-list [entries]="store.history.data() ?? []" />
            }
          </section>
        </div>

        <aside class="space-y-4">
          <section class="panel p-4" aria-labelledby="data-title">
            <h2 id="data-title" class="mb-3">Datos</h2>
            <dl class="grid grid-cols-[auto_1fr] gap-x-3 gap-y-2 text-sm">
              <dt class="text-muted">Categoría</dt>
              <dd>{{ t.categoryName ?? 'Sin clasificar' }}</dd>
              <dt class="text-muted">Técnico</dt>
              <dd>{{ t.technician?.fullName ?? 'Sin asignar' }}</dd>
              <dt class="text-muted">Solicitante</dt>
              <dd class="min-w-0 break-words">
                {{ t.requester.fullName }}
                @if (!isCustomer()) {
                  <span class="text-muted block text-xs">{{ t.requester.email }}</span>
                }
              </dd>
              @if (t.requester.customerName) {
                <dt class="text-muted">Cliente</dt>
                <dd>{{ t.requester.customerName }}</dd>
              }
              <dt class="text-muted">Creado</dt>
              <dd>{{ t.createdAt | dateTime }}</dd>
              <dt class="text-muted">Actualizado</dt>
              <dd>{{ t.updatedAt | dateTime }}</dd>
              @if (t.closedAt) {
                <dt class="text-muted">Cerrado</dt>
                <dd>{{ t.closedAt | dateTime }}</dd>
              }
            </dl>
            @if (isAdmin()) {
              <a [routerLink]="['/agente/tickets', t.id]" class="btn btn-secondary mt-4 w-full">
                <app-icon name="sparkle" [size]="14" />
                {{
                  t.actions.canAssign
                    ? 'Asignar técnico y ver expediente'
                    : 'Ver expediente del agente'
                }}
              </a>
            }
          </section>

          <app-sla-panel [sla]="t.sla" [resolvedAt]="t.resolvedAt" />

          <app-status-actions
            [statuses]="t.actions.statuses"
            [busy]="busy() === 'status'"
            [error]="errors()['status'] ?? null"
            [doneKey]="sent()['status'] ?? 0"
            (changeStatus)="changeStatus($event)"
          />

          @if (t.actions.canChangePriority) {
            <app-priority-form
              [priorities]="priorities()"
              [currentId]="t.priorityId"
              [busy]="busy() === 'priority'"
              [error]="errors()['priority'] ?? null"
              (changePriority)="changePriority($event)"
            />
          }
        </aside>
      </div>
    } @else if (store.error(); as e) {
      @if (e.status === 404) {
        <app-empty
          icon="search"
          title="Ticket no encontrado"
          hint="No existe o no tienes acceso a él."
        >
          <a [routerLink]="backLink()" class="btn btn-primary mt-2">{{ backLabel() }}</a>
        </app-empty>
      } @else {
        <app-error-state [message]="e.message" (retry)="store.refreshAll()" />
      }
    } @else {
      <app-loading variant="block" [rows]="6" label="Cargando ticket…" />
    }

    <p class="sr-only" aria-live="polite">{{ announcement() }}</p>
  `,
})
export class TicketDetailPage {
  protected readonly store = inject(TicketDetailStore);
  private readonly session = inject(SessionService);
  private readonly catalog = inject(CatalogService);

  /** Parámetro de ruta `:id` y query `?creado=1`. */
  readonly id = input.required({ transform: numberAttribute });
  readonly creado = input<string | undefined>();

  protected readonly created = computed(() => this.creado() === '1');
  protected readonly isCustomer = computed(() => this.session.role() === 'CUSTOMER');
  protected readonly isAdmin = computed(() => this.session.role() === 'ADMIN');
  protected readonly backLink = computed(() => (this.isCustomer() ? '/mis-tickets' : '/tickets'));
  protected readonly backLabel = computed(() =>
    this.isCustomer() ? 'Volver a mis tickets' : 'Volver a tickets',
  );

  protected readonly busy = signal<Busy>(null);
  protected readonly errors = signal<Partial<Record<Exclude<Busy, null>, string>>>({});
  protected readonly sent = signal<Partial<Record<Exclude<Busy, null>, number>>>({});
  protected readonly announcement = signal('');

  protected readonly priorities = toSignal(
    this.catalog.priorities().pipe(catchError(() => of([]))),
    { initialValue: [] },
  );

  constructor() {
    effect(() => {
      const id = this.id();
      if (Number.isInteger(id) && id > 0) this.store.open(id);
    });
  }

  protected changeStatus(body: StatusChangeRequest): void {
    void this.run('status', () => this.store.changeStatus(body), 'Estado actualizado.');
  }

  protected changePriority(body: PriorityChangeRequest): void {
    void this.run('priority', () => this.store.changePriority(body), 'Prioridad actualizada.');
  }

  protected addComment(body: NewComment): void {
    void this.run('comment', () => this.store.addComment(body), 'Comentario publicado.');
  }

  protected generateSuggestions(): void {
    void this.run(
      'suggestions',
      () => this.store.generateSuggestions(),
      'Sugerencias actualizadas.',
    );
  }

  protected respondSuggestion(id: number, accepted: boolean): void {
    void this.run(
      'suggestions',
      () => this.store.respondSuggestion(id, accepted),
      'Gracias, registramos tu respuesta.',
    );
  }

  /** Bloquea el doble clic, guarda el error de esa sección y anuncia el resultado. */
  private async run(
    key: Exclude<Busy, null>,
    task: () => Promise<{ message: string } | null>,
    okMessage: string,
  ): Promise<void> {
    if (this.busy()) return;
    this.busy.set(key);
    this.errors.update((e) => ({ ...e, [key]: undefined }));
    const error = await task();
    this.busy.set(null);
    if (error) {
      this.errors.update((e) => ({ ...e, [key]: error.message }));
      this.announcement.set(error.message);
    } else {
      this.sent.update((s) => ({ ...s, [key]: (s[key] ?? 0) + 1 }));
      this.announcement.set(okMessage);
    }
  }
}
