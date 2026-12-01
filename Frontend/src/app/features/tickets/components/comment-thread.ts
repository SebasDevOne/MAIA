import { ChangeDetectionStrategy, Component, effect, inject, input, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { roleLabel } from '@shared/domain/labels';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { textRule } from '@shared/forms/validators';
import { Icon } from '@shared/ui/icon';
import { Alert } from '@shared/ui/view-state';
import { DateTimePipe } from '@shared/util/date-time';
import { NewComment, TicketComment } from '../models/ticket.models';

/**
 * Conversación del ticket. El contenido se muestra como texto (interpolación), nunca como HTML.
 * Las notas internas solo las ve el equipo; el cliente no las recibe del servidor.
 */
@Component({
  selector: 'app-comment-thread',
  imports: [ReactiveFormsModule, FieldError, Icon, Alert, DateTimePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (comments().length === 0) {
      <p class="text-muted py-2 text-sm">Aún no hay comentarios.</p>
    } @else {
      <ol class="space-y-3">
        @for (c of comments(); track c.id) {
          <li
            class="rounded-md border p-3"
            [class.border-warning]="c.internal"
            [class.bg-warning-soft]="c.internal"
            [class.border-line]="!c.internal"
          >
            <div class="mb-1 flex flex-wrap items-center gap-x-2 text-xs">
              <span class="font-semibold">{{ c.authorName }}</span>
              <span class="text-muted">{{ role(c.authorRole) }}</span>
              <span class="text-muted">· {{ c.createdAt | dateTime }}</span>
              @if (c.internal) {
                <span class="text-warning inline-flex items-center gap-1 font-medium">
                  <app-icon name="lock" [size]="12" /> Nota interna
                </span>
              }
            </div>
            <p class="text-sm break-words whitespace-pre-line">{{ c.content }}</p>
          </li>
        }
      </ol>
    }

    @if (canComment()) {
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="mt-4 space-y-2">
        @if (error(); as e) {
          <app-alert tone="danger" class="block">{{ e }}</app-alert>
        }
        <label class="field-label" for="comment">Escribe un comentario</label>
        <textarea
          id="comment"
          rows="3"
          class="input"
          formControlName="content"
          [attr.aria-invalid]="invalid(form.controls.content)"
          aria-describedby="comment-error"
        ></textarea>
        <app-field-error id="comment-error" [control]="form.controls.content" />
        <div class="flex flex-wrap items-center gap-3">
          @if (canCommentInternally()) {
            <label class="flex items-center gap-1.5 text-sm">
              <input type="checkbox" formControlName="internal" />
              Nota interna (no la ve el cliente)
            </label>
          }
          <button type="submit" class="btn btn-primary ml-auto" [disabled]="busy()">
            {{ busy() ? 'Enviando…' : 'Comentar' }}
          </button>
        </div>
      </form>
    } @else {
      <p class="text-muted mt-3 text-sm">El ticket está cerrado y no admite comentarios.</p>
    }
  `,
})
export class CommentThread {
  readonly comments = input<TicketComment[]>([]);
  readonly canComment = input(false);
  readonly canCommentInternally = input(false);
  readonly busy = input(false);
  readonly error = input<string | null>(null);
  readonly sentKey = input(0);
  readonly send = output<NewComment>();

  protected readonly role = roleLabel;
  protected readonly invalid = isInvalid;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    content: ['', textRule('El comentario', { required: true, max: 5000, noNull: true })],
    internal: [false],
  });

  constructor() {
    effect(() => {
      this.sentKey();
      this.form.reset();
    });
  }

  protected submit(): void {
    if (this.busy()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const { content, internal } = this.form.getRawValue();
    this.send.emit({ content: content.trim(), internal: this.canCommentInternally() && internal });
  }
}
