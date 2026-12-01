import {
  ChangeDetectionStrategy,
  Component,
  computed,
  DestroyRef,
  ElementRef,
  inject,
  input,
  OnInit,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { safeReturnUrl } from '@core/auth/home-path';
import { SessionService } from '@core/auth/session.service';
import { toAppError } from '@core/http/app-error';
import { FieldError, isInvalid } from '@shared/forms/field-error';
import { focusFirstInvalid } from '@shared/forms/server-errors';
import { EMAIL_LOGIN, textRule } from '@shared/forms/validators';
import { Alert } from '@shared/ui/view-state';
import { AuthCard } from '../components/auth-card';

@Component({
  selector: 'app-login-page',
  imports: [ReactiveFormsModule, RouterLink, AuthCard, FieldError, Alert],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card title="Iniciar sesión" subtitle="Ingresa con tu correo para continuar.">
      @if (registered()) {
        <app-alert tone="success" class="mb-4 block">
          Cuenta creada. Ingresa con tu correo y contraseña.
        </app-alert>
      }
      @if (error(); as e) {
        <app-alert tone="danger" class="mb-4 block">{{ e }}</app-alert>
      }
      @if (lockedSeconds() > 0) {
        <app-alert tone="warning" class="mb-4 block">
          Por seguridad el ingreso está bloqueado. Podrás intentarlo de nuevo en
          <strong>{{ lockedText() }}</strong>.
        </app-alert>
      }

      <form [formGroup]="form" (ngSubmit)="submit()" novalidate class="space-y-4">
        <div>
          <label class="field-label" for="email">Correo</label>
          <input
            id="email"
            type="email"
            class="input"
            formControlName="email"
            autocomplete="username"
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
            autocomplete="current-password"
            [attr.aria-invalid]="invalid(form.controls.password)"
            aria-describedby="password-error"
          />
          <app-field-error id="password-error" [control]="form.controls.password" />
        </div>
        <button
          type="submit"
          class="btn btn-primary w-full py-2.5"
          [disabled]="submitting() || lockedSeconds() > 0"
        >
          {{ submitting() ? 'Ingresando…' : 'Ingresar' }}
        </button>
      </form>

      <p footer>
        ¿No tienes cuenta? <a routerLink="/registro" class="text-primary underline">Regístrate</a>
      </p>
    </app-auth-card>
  `,
})
export class LoginPage implements OnInit {
  private readonly session = inject(SessionService);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Query params (withComponentInputBinding). */
  readonly returnUrl = input<string | undefined>();
  readonly registrado = input<string | undefined>();
  readonly email = input<string | undefined>();

  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: [
      '',
      textRule('El correo', {
        required: true,
        max: 150,
        pattern: EMAIL_LOGIN,
        patternMessage: 'Escribe un correo válido.',
      }),
    ],
    // Sin política de registro: hay cuentas con claves más cortas.
    password: ['', textRule('La contraseña', { required: true, max: 128, trim: false })],
  });

  protected readonly submitting = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly lockedSeconds = signal(0);
  protected readonly registered = computed(() => this.registrado() === '1');
  protected readonly lockedText = computed(() => {
    const s = this.lockedSeconds();
    const m = Math.floor(s / 60);
    return m > 0 ? `${m} min ${String(s % 60).padStart(2, '0')} s` : `${s} s`;
  });
  protected readonly invalid = isInvalid;

  private timer: ReturnType<typeof setInterval> | undefined;

  constructor() {
    inject(DestroyRef).onDestroy(() => clearInterval(this.timer));
  }

  ngOnInit(): void {
    const email = this.email();
    if (email) this.form.controls.email.setValue(email);
  }

  async submit(): Promise<void> {
    if (this.submitting() || this.lockedSeconds() > 0) return;
    this.error.set(null);
    if (this.form.invalid) {
      focusFirstInvalid(this.form, this.host.nativeElement);
      return;
    }
    this.submitting.set(true);
    const { email, password } = this.form.getRawValue();
    try {
      await this.session.login({ email: email.trim(), password });
      const target = safeReturnUrl(this.returnUrl()) ?? this.session.homePath();
      await this.router.navigateByUrl(target);
    } catch (e) {
      const err = toAppError(e);
      this.error.set(err.message);
      if (err.status === 429) this.startCountdown(err.retryAfterSeconds ?? 60);
    } finally {
      this.submitting.set(false);
    }
  }

  private startCountdown(seconds: number): void {
    clearInterval(this.timer);
    this.lockedSeconds.set(seconds);
    this.timer = setInterval(() => {
      const next = this.lockedSeconds() - 1;
      this.lockedSeconds.set(Math.max(0, next));
      if (next <= 0) {
        clearInterval(this.timer);
        this.error.set(null);
      }
    }, 1000);
  }
}
