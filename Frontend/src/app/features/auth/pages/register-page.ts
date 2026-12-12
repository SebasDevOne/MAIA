import { ChangeDetectionStrategy, Component, ElementRef, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidatorFn } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { SessionService } from '@core/auth/session.service';
import { toAppError } from '@core/http/app-error';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { applyServerErrors, focusFirstInvalid } from '@shared/forms/server-errors';
import {
  EMAIL_REGISTER,
  PASSWORD_REQUIREMENTS,
  passwordPolicy,
  textRule,
} from '@shared/forms/validators';
import { Icon } from '@shared/ui/icon';
import { Alert } from '@shared/ui/view-state';
import { firstValueFrom } from 'rxjs';
import { AuthCard } from '../components/auth-card';
import { RegistrationService } from '../data-access/registration.service';

const sameAs =
  (other: AbstractControl<string>): ValidatorFn =>
  (control) =>
    control.value === other.value ? null : { mismatch: 'Las contraseñas no coinciden.' };

@Component({
  selector: 'app-register-page',
  imports: [ReactiveFormsModule, RouterLink, AuthCard, FieldError, Alert, Icon],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './register-page.html',
})
export class RegisterPage {
  private readonly registration = inject(RegistrationService);
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly fb = inject(FormBuilder).nonNullable;

  protected readonly form = this.fb.group({
    fullName: ['', textRule('El nombre', { required: true, max: 120, noNull: true })],
    email: [
      '',
      textRule('El correo', {
        required: true,
        max: 150,
        noNull: true,
        pattern: EMAIL_REGISTER,
        patternMessage: 'Escribe un correo válido (ejemplo: nombre@empresa.com).',
      }),
    ],
    password: ['', passwordPolicy()],
    confirm: [''],
  });

  protected readonly requirements = PASSWORD_REQUIREMENTS;
  protected readonly password = toSignal(this.form.controls.password.valueChanges, {
    initialValue: '',
  });
  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly invalid = isInvalid;

  constructor() {
    this.form.controls.confirm.addValidators(sameAs(this.form.controls.password));
    this.form.controls.password.valueChanges.subscribe(() =>
      this.form.controls.confirm.updateValueAndValidity({ emitEvent: false }),
    );
  }

  async submit(): Promise<void> {
    if (this.submitting()) return;
    this.error.set(null);
    if (this.form.invalid) {
      focusFirstInvalid(this.form, this.host.nativeElement);
      return;
    }
    this.submitting.set(true);
    const { fullName, email, password } = this.form.getRawValue();
    const body = { fullName: fullName.trim(), email: email.trim(), password };
    try {
      await firstValueFrom(this.registration.register(body));
    } catch (e) {
      const err = toAppError(e);
      const unplaced = applyServerErrors(this.form, err.fieldErrors);
      this.error.set(unplaced.length ? unplaced.join(' ') : err.message);
      this.submitting.set(false);
      return;
    }
    // El registro no entrega tokens: se inicia sesión con las mismas credenciales.
    try {
      await this.session.login({ email: body.email, password });
      await this.router.navigateByUrl('/tickets/nuevo');
    } catch {
      await this.router.navigate(['/ingresar'], {
        queryParams: { registrado: '1', email: body.email },
      });
    } finally {
      this.submitting.set(false);
    }
  }
}
