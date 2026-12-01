import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from '@shared/ui/icon';
import { Alert } from '@shared/ui/view-state';
import { TicketSuggestion } from '../models/ticket.models';

/**
 * Sugerencias de solución (artículos de conocimiento o tickets parecidos). El puntaje es de
 * similitud relativa, no un porcentaje: se muestra solo para ordenar la confianza.
 */
@Component({
  selector: 'app-suggestions-panel',
  imports: [RouterLink, Icon, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="mb-3 flex flex-wrap items-center justify-between gap-2">
      <p class="text-muted text-sm">
        Artículos y tickets parecidos que pueden ayudarte a resolverlo.
      </p>
      <button type="button" class="btn btn-secondary" (click)="generate.emit()" [disabled]="busy()">
        <app-icon name="sparkle" [size]="14" /> {{ busy() ? 'Buscando…' : 'Buscar sugerencias' }}
      </button>
    </div>
    @if (error(); as e) {
      <app-alert tone="danger" class="mb-3 block">{{ e }}</app-alert>
    }
    @if (suggestions().length === 0) {
      <p class="text-muted text-sm">No hay sugerencias todavía. Pulsa “Buscar sugerencias”.</p>
    } @else {
      <ul class="space-y-3">
        @for (s of suggestions(); track s.id) {
          <li class="border-line rounded-md border p-3">
            <div class="flex flex-wrap items-start justify-between gap-2">
              <div class="min-w-0">
                <p class="text-muted text-xs">
                  {{ s.articleId ? 'Artículo de conocimiento' : 'Ticket parecido' }} · similitud
                  {{ s.score.toFixed(2) }}
                </p>
                <p class="font-medium break-words">
                  @if (s.similarTicketId) {
                    <a
                      [routerLink]="['/tickets', s.similarTicketId]"
                      class="text-primary underline"
                      >{{ s.title }}</a
                    >
                  } @else {
                    {{ s.title }}
                  }
                </p>
              </div>
              @if (s.accepted === true) {
                <span class="text-success inline-flex items-center gap-1 text-xs font-medium">
                  <app-icon name="check" [size]="12" /> Sirvió
                </span>
              } @else if (s.accepted === false) {
                <span class="text-muted inline-flex items-center gap-1 text-xs font-medium">
                  <app-icon name="x" [size]="12" /> No sirvió
                </span>
              }
            </div>
            <p class="text-muted mt-1 text-sm break-words whitespace-pre-line">{{ s.snippet }}</p>
            @if (s.accepted === null) {
              <div class="mt-2 flex gap-2">
                <button
                  type="button"
                  class="btn btn-secondary"
                  [disabled]="busy()"
                  (click)="respond.emit({ id: s.id, accepted: true })"
                >
                  <app-icon name="check" [size]="14" /> Me sirvió
                </button>
                <button
                  type="button"
                  class="btn btn-ghost"
                  [disabled]="busy()"
                  (click)="respond.emit({ id: s.id, accepted: false })"
                >
                  <app-icon name="x" [size]="14" /> No me sirvió
                </button>
              </div>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class SuggestionsPanel {
  readonly suggestions = input<TicketSuggestion[]>([]);
  readonly busy = input(false);
  readonly error = input<string | null>(null);
  readonly generate = output();
  readonly respond = output<{ id: number; accepted: boolean }>();
}
