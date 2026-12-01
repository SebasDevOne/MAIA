import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { Subscription } from 'rxjs';
import { firstError } from './validators';

/**
 * Muestra el primer error del control cuando ya fue tocado. Su `id` se enlaza con
 * `aria-describedby` del campo y el texto se anuncia (aria-live).
 *
 *   <input id="title" formControlName="title" [attr.aria-invalid]="invalid(form.controls.title)"
 *          aria-describedby="title-error" />
 *   <app-field-error id="title-error" [control]="form.controls.title" />
 */
@Component({
  selector: 'app-field-error',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { class: 'block', 'aria-live': 'polite' },
  template: `
    @if (message(); as m) {
      <p class="text-danger mt-1 text-xs">{{ m }}</p>
    }
  `,
})
export class FieldError {
  readonly control = input.required<AbstractControl>();
  protected readonly message = signal<string | null>(null);

  constructor() {
    let sub: Subscription | undefined;
    effect(() => {
      const control = this.control();
      sub?.unsubscribe();
      const update = () =>
        this.message.set(control.touched && control.invalid ? firstError(control.errors) : null);
      update();
      sub = control.events.subscribe(update);
    });
    inject(DestroyRef).onDestroy(() => sub?.unsubscribe());
  }
}

/** Para `[attr.aria-invalid]`: true solo si el control fue tocado y es inválido. */
export function isInvalid(control: AbstractControl): boolean {
  return control.touched && control.invalid;
}
