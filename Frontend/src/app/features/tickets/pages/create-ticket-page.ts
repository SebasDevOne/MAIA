import {
  ChangeDetectionStrategy,
  Component,
  computed,
  ElementRef,
  inject,
  signal,
} from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { toAppError } from '@core/http/app-error';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { applyServerErrors, focusFirstInvalid } from '@shared/forms/server-errors';
import { codePointLength, textRule } from '@shared/forms/validators';
import { PageHeader } from '@shared/ui/page-header';
import { Alert } from '@shared/ui/view-state';
import { firstValueFrom } from 'rxjs';
import { TicketsApi } from '../data-access/tickets.api';

const TITLE_MAX = 120;
const DESCRIPTION_MAX = 5000;

@Component({
  selector: 'app-create-ticket-page',
  imports: [ReactiveFormsModule, RouterLink, PageHeader, FieldError, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-page-header
      title="Nuevo ticket"
      subtitle="Cuéntanos qué pasa. El agente de MAIA lo clasifica, le da prioridad y lo asigna a un técnico."
    />
    <section class="panel max-w-3xl p-5">
      @if (error(); as e) {
        <app-alert tone="danger" class="mb-4 block">{{ e }}</app-alert>
      }
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="space-y-4">
        <div>
          <label class="field-label" for="title">Título</label>
          <input
            id="title"
            class="input"
            formControlName="title"
            placeholder="Ejemplo: No puedo imprimir desde mi equipo"
            [attr.aria-invalid]="invalid(form.controls.title)"
            aria-describedby="title-help title-error"
          />
          <div class="text-muted mt-1 flex justify-between text-xs">
            <span id="title-help">Entre 5 y {{ titleMax }} caracteres.</span>
            <span aria-hidden="true">{{ titleLength() }}/{{ titleMax }}</span>
          </div>
          <app-field-error id="title-error" [control]="form.controls.title" />
        </div>
        <div>
          <label class="field-label" for="description">Descripción</label>
          <textarea
            id="description"
            rows="8"
            class="input"
            formControlName="description"
            placeholder="¿Qué intentabas hacer? ¿Qué mensaje aparece? ¿Desde cuándo ocurre?"
            [attr.aria-invalid]="invalid(form.controls.description)"
            aria-describedby="description-help description-error"
          ></textarea>
          <div class="text-muted mt-1 flex justify-between text-xs">
            <span id="description-help">Entre 10 y {{ descriptionMax }} caracteres.</span>
            <span aria-hidden="true">{{ descriptionLength() }}/{{ descriptionMax }}</span>
          </div>
          <app-field-error id="description-error" [control]="form.controls.description" />
        </div>
        <div class="flex flex-wrap gap-2">
          <button type="submit" class="btn btn-primary" [disabled]="submitting()">
            {{ submitting() ? 'Enviando…' : 'Crear ticket' }}
          </button>
          <a routerLink="/mis-tickets" class="btn btn-secondary">Cancelar</a>
        </div>
      </form>
    </section>
  `,
})
export class CreateTicketPage {
  private readonly api = inject(TicketsApi);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly titleMax = TITLE_MAX;
  protected readonly descriptionMax = DESCRIPTION_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    title: ['', textRule('El título', { required: true, min: 5, max: TITLE_MAX, noNull: true })],
    description: [
      '',
      textRule('La descripción', { required: true, min: 10, max: DESCRIPTION_MAX, noNull: true }),
    ],
  });

  private readonly title = toSignal(this.form.controls.title.valueChanges, { initialValue: '' });
  private readonly description = toSignal(this.form.controls.description.valueChanges, {
    initialValue: '',
  });
  protected readonly titleLength = computed(() => codePointLength(this.title().trim()));
  protected readonly descriptionLength = computed(() => codePointLength(this.description().trim()));
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly invalid = isInvalid;

  async submit(): Promise<void> {
    if (this.submitting()) return;
    this.error.set(null);
    if (this.form.invalid) {
      focusFirstInvalid(this.form, this.host.nativeElement);
      return;
    }
    this.submitting.set(true);
    const { title, description } = this.form.getRawValue();
    try {
      const created = await firstValueFrom(
        this.api.create({ title: title.trim(), description: description.trim() }),
      );
      await this.router.navigate(['/tickets', created.id], { queryParams: { creado: 1 } });
    } catch (e) {
      const err = toAppError(e);
      const unplaced = applyServerErrors(this.form, err.fieldErrors);
      this.error.set(unplaced.length ? unplaced.join(' ') : err.message);
      this.submitting.set(false);
    }
  }
}
