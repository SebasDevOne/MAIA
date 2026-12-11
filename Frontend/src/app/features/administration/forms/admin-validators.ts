import { afterNextRender, Injector, WritableSignal } from '@angular/core';
import { AbstractControl, FormGroup, ValidationErrors, ValidatorFn } from '@angular/forms';
import { AppError } from '@core/http/app-error';
import { applyServerErrors } from '@shared/forms/server-errors';

/*
 * Reglas de Administración que replican las del backend (controladores y modelos de dominio de
 * `com.maia.administration`). Los patrones con \p{L} llevan la bandera `u`.
 */

/** Nombre de categoría: empieza con letra o número; admite espacios y . , & / ( ) _ - */
export const CATEGORY_NAME = /^[\p{L}0-9][\p{L}0-9 .,&/()_-]*$/u;
export const CATEGORY_NAME_MESSAGE =
  'El nombre solo admite letras, números, espacios y . , & / ( ) _ - (y empieza con letra o número).';

/** Tipo de cliente: 2 a 30 caracteres, empieza con letra (el backend lo guarda en mayúsculas). */
export const CUSTOMER_TYPE_NAME = /^[A-Za-z][A-Za-z0-9_-]{1,29}$/;
export const CUSTOMER_TYPE_NAME_MESSAGE =
  'El nombre admite de 2 a 30 caracteres sin tildes ni espacios: letras, números, guion y guion bajo, y empieza con letra.';

/** NIT o identificación del cliente (opcional). */
export const TAX_ID = /^[A-Za-z0-9][A-Za-z0-9.-]{2,19}$/;
export const TAX_ID_MESSAGE =
  'La identificación admite de 3 a 20 caracteres: letras, números, punto o guion.';

/** Nombre de un técnico. */
export const PERSON_NAME = /^\p{L}[\p{L} .'-]*$/u;
export const PERSON_NAME_MESSAGE =
  'El nombre solo admite letras, espacios, punto, apóstrofo o guion.';

/** Teléfono (opcional). */
export const PHONE = /^\+?[0-9 ()-]{7,20}$/;
export const PHONE_MESSAGE = 'El teléfono admite de 7 a 20 caracteres: números, espacios, + ( ) -.';

/** Contraseña inicial de un técnico: 8 a 72 caracteres con al menos una letra y un número. */
export const TECHNICIAN_PASSWORD = /^(?=.*[A-Za-z])(?=.*\d).{8,72}$/;

export function technicianPassword(): ValidatorFn {
  return (control) => {
    const value = String(control.value ?? '');
    if (!value) return { required: 'La contraseña es obligatoria.' };
    return TECHNICIAN_PASSWORD.test(value)
      ? null
      : {
          passwordPolicy:
            'La contraseña debe tener de 8 a 72 caracteres, con al menos una letra y un número.',
        };
  };
}

function numeric(control: AbstractControl | null): number | null {
  const raw: unknown = control?.value;
  if (raw === null || raw === undefined || raw === '') return null;
  const n = Number(raw);
  return Number.isFinite(n) ? n : null;
}

/**
 * Reglas cruzadas de una regla SLA (como `SlaRule` del backend): la resolución no puede ser menor
 * que la respuesta y el umbral de alerta debe ser menor que el de escalamiento.
 */
export function slaRuleValidator(): ValidatorFn {
  return (group): ValidationErrors | null => {
    const errors: ValidationErrors = {};
    const response = numeric(group.get('responseMinutes'));
    const resolution = numeric(group.get('resolutionMinutes'));
    const alert = numeric(group.get('alertThresholdPct'));
    const escalation = numeric(group.get('escalationThresholdPct'));
    if (response !== null && resolution !== null && resolution < response) {
      errors['resolutionBeforeResponse'] =
        'El tiempo de resolución no puede ser menor al tiempo de respuesta.';
    }
    if (alert !== null && escalation !== null && alert >= escalation) {
      errors['alertAfterEscalation'] =
        'El umbral de alerta debe ser menor al umbral de escalamiento.';
    }
    return Object.keys(errors).length ? errors : null;
  };
}

/** Número de un campo de formulario (acepta coma decimal). */
export function toNumber(value: unknown): number {
  return typeof value === 'number' ? value : Number(String(value ?? '').replace(',', '.'));
}

/** Texto recortado, o null si queda vacío (para campos opcionales). */
export function trimOrNull(value: string | null | undefined): string | null {
  const text = (value ?? '').trim();
  return text ? text : null;
}

/**
 * Lleva un error del servidor a un formulario: los errores por campo van junto a cada control y el
 * resto (o el `detail`, como un 409 por nombre duplicado) arriba del formulario.
 */
export function showFormError(
  form: FormGroup,
  error: AppError,
  target: WritableSignal<string | null>,
): void {
  const unplaced = applyServerErrors(form, error.fieldErrors);
  const placed = Object.keys(error.fieldErrors).length - unplaced.length;
  target.set(unplaced.length ? unplaced.join(' ') : placed > 0 ? null : error.message);
}

/** Tras pintar el formulario abierto (marcado con `data-autofocus`), lleva el foco a su primer campo. */
export function focusOpenForm(host: HTMLElement, injector: Injector): void {
  afterNextRender(
    () =>
      host
        .querySelector<HTMLElement>(
          '[data-autofocus] input, [data-autofocus] select, [data-autofocus] textarea',
        )
        ?.focus(),
    { injector },
  );
}
