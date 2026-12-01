import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * Validadores que replican las reglas del backend. Cada error lleva su mensaje en español como
 * valor, así `<app-field-error>` lo muestra sin tablas aparte. Las longitudes se cuentan por puntos
 * de código y, donde el servidor recorta espacios, se valida sobre el valor recortado.
 */

/** Longitud en puntos de código (un emoji o una letra con tilde compuesta cuentan como uno). */
export function codePointLength(value: string): number {
  return [...value].length;
}

/** "El título es obligatorio" / "La descripción es obligatoria": concuerda con el artículo. */
function required(label: string): string {
  return `${label} es ${/^(la|las)\s/i.test(label) ? 'obligatoria' : 'obligatorio'}.`;
}

function text(control: AbstractControl, trim: boolean): string {
  const v: unknown = control.value;
  if (v === null || v === undefined) return '';
  const s = String(v);
  return trim ? s.trim() : s;
}

export interface TextRule {
  required?: boolean;
  min?: number;
  max?: number;
  /** Recorta antes de validar (por defecto sí, como el servidor). */
  trim?: boolean;
  pattern?: RegExp;
  patternMessage?: string;
  /** Rechaza el carácter nulo \x00 (el backend lo prohíbe). */
  noNull?: boolean;
}

/** Validador de texto con todas las reglas habituales en uno. */
export function textRule(label: string, rule: TextRule): ValidatorFn {
  return (control) => {
    const value = text(control, rule.trim ?? true);
    if (!value) return rule.required ? { required: required(label) } : null;
    const len = codePointLength(value);
    if (rule.min !== undefined && len < rule.min) {
      return { minlength: `${label} debe tener al menos ${rule.min} caracteres.` };
    }
    if (rule.max !== undefined && len > rule.max) {
      return { maxlength: `${label} admite máximo ${rule.max} caracteres (llevas ${len}).` };
    }
    if (rule.noNull && value.includes('\u0000')) {
      return { nullChar: `${label} no puede contener caracteres nulos.` };
    }
    if (rule.pattern && !rule.pattern.test(value)) {
      return { pattern: rule.patternMessage ?? `${label} no tiene un formato válido.` };
    }
    return null;
  };
}

/** Correo genérico (login). */
export const EMAIL_LOGIN = /^[^\s@]+@[^\s@]+$/;
/** Correo del registro (igual que el backend). */
export const EMAIL_REGISTER = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
/** Correo de técnicos y usuarios administrados. */
export const EMAIL_STRICT = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;

/** Política de contraseña del registro y de usuarios creados por el administrador. */
export const PASSWORD_POLICY =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[!@#$%&*._-])[A-Za-z0-9!@#$%&*._-]{12,72}$/;

export interface PasswordRequirement {
  id: string;
  label: string;
  test: (value: string) => boolean;
}

/** Requisitos de la política, para mostrarlos en vivo mientras se escribe. */
export const PASSWORD_REQUIREMENTS: PasswordRequirement[] = [
  {
    id: 'length',
    label: 'Entre 12 y 72 caracteres',
    test: (v) => v.length >= 12 && v.length <= 72,
  },
  { id: 'lower', label: 'Una letra minúscula', test: (v) => /[a-z]/.test(v) },
  { id: 'upper', label: 'Una letra mayúscula', test: (v) => /[A-Z]/.test(v) },
  { id: 'digit', label: 'Un número', test: (v) => /[0-9]/.test(v) },
  { id: 'symbol', label: 'Un símbolo de !@#$%&*._-', test: (v) => /[!@#$%&*._-]/.test(v) },
  {
    id: 'charset',
    label: 'Solo letras sin tilde, números y esos símbolos',
    test: (v) => v.length > 0 && /^[A-Za-z0-9!@#$%&*._-]+$/.test(v),
  },
];

export function passwordPolicy(): ValidatorFn {
  return (control) => {
    const value = text(control, false);
    if (!value) return { required: 'La contraseña es obligatoria.' };
    return PASSWORD_POLICY.test(value)
      ? null
      : { passwordPolicy: 'La contraseña no cumple todos los requisitos.' };
  };
}

export interface NumberRule {
  required?: boolean;
  min?: number;
  max?: number;
  integer?: boolean;
  maxDecimals?: number;
}

/** Validador numérico (enteros o decimales con tope de decimales). */
export function numberRule(label: string, rule: NumberRule): ValidatorFn {
  return (control) => {
    const raw: unknown = control.value;
    if (raw === null || raw === undefined || raw === '') {
      return rule.required ? { required: required(label) } : null;
    }
    const n = typeof raw === 'number' ? raw : Number(String(raw).replace(',', '.'));
    if (!Number.isFinite(n)) return { number: `${label} debe ser un número.` };
    if (rule.integer && !Number.isInteger(n)) return { integer: `${label} debe ser un entero.` };
    if (rule.maxDecimals !== undefined) {
      const decimals = String(raw).split(/[.,]/)[1]?.length ?? 0;
      if (decimals > rule.maxDecimals) {
        return { decimals: `${label} admite máximo ${rule.maxDecimals} decimales.` };
      }
    }
    if (rule.min !== undefined && n < rule.min) {
      return { min: `${label} debe ser mayor o igual a ${rule.min}.` };
    }
    if (rule.max !== undefined && n > rule.max) {
      return { max: `${label} debe ser menor o igual a ${rule.max}.` };
    }
    return null;
  };
}

/** Primer mensaje de error de un control, o null. */
export function firstError(errors: ValidationErrors | null): string | null {
  if (!errors) return null;
  for (const value of Object.values(errors)) {
    if (typeof value === 'string') return value;
  }
  return Object.keys(errors).length ? 'Revisa este campo.' : null;
}
