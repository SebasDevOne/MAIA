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
  template: `
    <app-auth-card title="Crear cuenta">
      <p class="text-muted mb-4 text-sm">
        Regístrate como cliente para reportar incidentes y seguir su atención.
      </p>
      @if (error(); as e) {
        <app-alert tone="danger" class="mb-4 block">{{ e }}</app-alert>
      }
      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="space-y-4">
        <div>
          <label class="field-label" for="fullName">Nombre completo</label>
          <input
            id="fullName"
            class="input"
            formControlName="fullName"
            autocomplete="name"
            [attr.aria-invalid]="invalid(form.controls.fullName)"
            aria-describedby="fullName-error"
          />
          <app-field-error id="fullName-error" [control]="form.controls.fullName" />
        </div>
        <div>
          <label class="field-label" for="email">Correo</label>
          <input
            id="email"
            type="email"
            class="input"
            formControlName="email"
            autocomplete="email"
            [attr.aria-invalid]="invalid(form.controls.email)"
            aria-describedby="email-error"
          />
          <app-field-error id="email-error" [control]="form.controls.email" />
        </div>
        <div>
          <label class="field-label" for="password">Contraseña</label>
          <input
            id="password"
            type="password"
            class="input"
            formControlName="password"
            autocomplete="new-password"
            [attr.aria-invalid]="invalid(form.controls.password)"
            aria-describedby="password-reqs password-error"
          />
          <ul
            id="password-reqs"
            class="mt-2 space-y-0.5 text-xs"
            aria-label="Requisitos de la contraseña"
          >
            @for (req of requirements; track req.id) {
              @let ok = req.test(password());
              <li
                class="flex items-center gap-1.5"
                [class.text-success]="ok"
                [class.text-muted]="!ok"
              >
                <app-icon [name]="ok ? 'check' : 'minus'" [size]="12" />
                <span>{{ req.label }}</span>
                <span class="sr-only">{{ ok ? '(cumple)' : '(falta)' }}</span>
              </li>
            }
          </ul>
          <app-field-error id="password-error" [control]="form.controls.password" />
        </div>
        <div>
          <label class="field-label" for="confirm">Repite la contraseña</label>
          <input
            id="confirm"
            type="password"
            class="input"
            formControlName="confirm"
            autocomplete="new-password"
            [attr.aria-invalid]="invalid(form.controls.confirm)"
            aria-describedby="confirm-error"
          />
          <app-field-error id="confirm-error" [control]="form.controls.confirm" />
        </div>
        <button type="submit" class="btn btn-primary w-full" [disabled]="submitting()">
          {{ submitting() ? 'Creando cuenta…' : 'Crear cuenta' }}
        </button>
      </form>
      <p footer>
        ¿Ya tienes cuenta?
        <a routerLink="/ingresar" class="text-primary underline">Inicia sesión</a>
      </p>
    </app-auth-card>
  `,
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
