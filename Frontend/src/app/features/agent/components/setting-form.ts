import { ChangeDetectionStrategy, Component, computed, effect, input, output } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, ValidatorFn } from '@angular/forms';
import { firstError } from '@shared/forms/validators';
import { AgentSetting } from '../models/agent.models';

interface SettingRule {
  min: number;
  max: number;
  integer: boolean;
}

const RULES: Record<string, SettingRule> = {
  CONFIDENCE_THRESHOLD: { min: 0, max: 1, integer: false },
  ESCALATION_COOLDOWN_MINUTES: { min: 0, max: 1440, integer: true },
  ESCALATION_SCAN_INTERVAL_MS: { min: 5000, max: 86400000, integer: true },
  TRIAGE_RECOVERY_AFTER_MINUTES: { min: 1, max: 1440, integer: true },
  TRIAGE_MAX_ATTEMPTS: { min: 1, max: 10, integer: true },
  SIMILARITY_MIN_SCORE: { min: 0, max: 1, integer: false },
  SUGGESTIONS_MAX: { min: 1, max: 20, integer: true },
};

function settingValidator(rule: SettingRule): ValidatorFn {
  return (control) => {
    const raw = String(control.value ?? '').trim();
    if (!raw) return { required: 'El valor es obligatorio.' };
    const match = /^([+-]?)(?:(\d+)(?:\.(\d*))?|\.(\d+))(?:[eE]([+-]?\d+))?$/.exec(raw);
    if (raw.length > 250 || !match) {
      return { number: 'Introduce un número válido usando punto decimal.' };
    }
    const fraction = match[3] ?? match[4] ?? '';
    let digits = ((match[2] ?? '') + fraction).replace(/^0+/, '');
    if (!digits)
      return rule.min === 0
        ? null
        : { range: `El valor debe estar entre ${rule.min} y ${rule.max}.` };
    if (match[1] === '-') return { range: `El valor debe estar entre ${rule.min} y ${rule.max}.` };
    let scale = Number(match[5] ?? '0') - fraction.length;
    const trailing = /0+$/.exec(digits)?.[0].length ?? 0;
    if (trailing) {
      digits = digits.slice(0, -trailing);
      scale += trailing;
    }
    if (rule.integer && scale < 0) return { integer: 'El valor debe ser entero.' };
    if (
      compareInteger(digits, scale, rule.min) < 0 ||
      compareInteger(digits, scale, rule.max) > 0
    ) {
      return { range: `El valor debe estar entre ${rule.min} y ${rule.max}.` };
    }
    return null;
  };
}

function compareInteger(digits: string, scale: number, bound: number): number {
  if (bound === 0) return 1;
  const limit = String(bound);
  const length = digits.length + scale;
  if (length !== limit.length) return length < limit.length ? -1 : 1;
  const integral = digits.slice(0, length).padEnd(length, '0');
  if (integral !== limit) return integral < limit ? -1 : 1;
  return digits.slice(length).length ? 1 : 0;
}

@Component({
  selector: 'app-agent-setting-form',
  imports: [ReactiveFormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <article class="panel p-4">
      <h2 class="text-sm font-semibold">{{ setting().key }}</h2>
      @if (setting().description; as description) {
        <p class="text-muted mt-1 text-sm">{{ description }}</p>
      }
      @if (rule(); as limits) {
        <form
          [formGroup]="form"
          (ngSubmit)="submit()"
          novalidate
          class="mt-3 flex flex-wrap items-end gap-3"
        >
          <div>
            <label class="field-label" [for]="'setting-' + setting().key">
              Valor ({{ limits.min }}–{{ limits.max }}{{ limits.integer ? ', entero' : '' }})
            </label>
            <input
              class="input"
              [id]="'setting-' + setting().key"
              formControlName="value"
              inputmode="decimal"
              [attr.aria-invalid]="form.controls.value.touched && form.controls.value.invalid"
              [attr.aria-describedby]="'setting-error-' + setting().key"
            />
            <p
              class="text-danger mt-1 text-xs"
              [id]="'setting-error-' + setting().key"
              aria-live="polite"
            >
              {{ form.controls.value.touched ? error(form.controls.value.errors) : '' }}
            </p>
          </div>
          <button type="submit" class="btn btn-primary" [disabled]="busy()">
            {{ busy() ? 'Guardando…' : 'Guardar' }}
          </button>
        </form>
      } @else {
        <p class="text-warning mt-2 text-sm">
          No se puede editar esta clave: sus reglas de validación son desconocidas.
        </p>
        <p class="text-sm">Valor actual: {{ setting().value }}</p>
      }
    </article>
  `,
})
export class SettingForm {
  readonly setting = input.required<AgentSetting>();
  readonly busy = input(false);
  readonly save = output<{ key: string; value: string }>();
  protected readonly error = firstError;
  protected readonly rule = computed(() => RULES[this.setting().key] ?? null);
  protected readonly form = new FormGroup({
    value: new FormControl('', { nonNullable: true }),
  });

  constructor() {
    effect(() => {
      const setting = this.setting();
      const rule = this.rule();
      this.form.controls.value.setValidators(rule ? settingValidator(rule) : null);
      this.form.reset({ value: setting.value });
    });
  }

  protected submit(): void {
    if (this.busy() || !this.rule()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.save.emit({ key: this.setting().key, value: this.form.controls.value.value.trim() });
  }
}
