import { signal } from '@angular/core';
import { FormControl, FormGroup } from '@angular/forms';
import { AppError } from '@core/http/app-error';
import { firstError, textRule } from '@shared/forms/validators';
import { formatMinutes } from '../util/format-minutes';
import {
  CATEGORY_NAME,
  CUSTOMER_TYPE_NAME,
  PERSON_NAME,
  PHONE,
  showFormError,
  slaRuleValidator,
  TAX_ID,
  technicianPassword,
  trimOrNull,
} from './admin-validators';

describe('reglas de Administración', () => {
  it('nombres de categoría con letras con tilde y símbolos permitidos', () => {
    expect(CATEGORY_NAME.test('Redes y telecomunicación')).toBe(true);
    expect(CATEGORY_NAME.test('Hardware (equipos)')).toBe(true);
    expect(CATEGORY_NAME.test('-Redes')).toBe(false);
    expect(CATEGORY_NAME.test('Redes!')).toBe(false);
  });

  it('tipo de cliente sin espacios ni tildes, de 2 a 30', () => {
    expect(CUSTOMER_TYPE_NAME.test('VIP')).toBe(true);
    expect(CUSTOMER_TYPE_NAME.test('gold_plus')).toBe(true);
    expect(CUSTOMER_TYPE_NAME.test('V')).toBe(false);
    expect(CUSTOMER_TYPE_NAME.test('1VIP')).toBe(false);
    expect(CUSTOMER_TYPE_NAME.test('Básico')).toBe(false);
  });

  it('identificación, teléfono y nombre de persona', () => {
    expect(TAX_ID.test('900.123.456-7')).toBe(true);
    expect(TAX_ID.test('ab')).toBe(false);
    expect(PHONE.test('+57 (601) 555-1234')).toBe(true);
    expect(PHONE.test('12345')).toBe(false);
    expect(PERSON_NAME.test("María José O'Neil")).toBe(true);
    expect(PERSON_NAME.test('Ana2')).toBe(false);
  });

  it('el validador de texto aplica el patrón unicode', () => {
    const v = textRule('El nombre', { required: true, max: 80, pattern: CATEGORY_NAME });
    expect(firstError(v(new FormControl('Ñandú')))).toBeNull();
    expect(firstError(v(new FormControl('*')))).toContain('formato');
  });

  it('contraseña del técnico: 8 a 72 con letra y número', () => {
    const v = technicianPassword();
    expect(v(new FormControl('clave1234'))).toBeNull();
    expect(v(new FormControl('soloLetras'))).not.toBeNull();
    expect(v(new FormControl('1234567'))).not.toBeNull();
    expect(firstError(v(new FormControl('')))).toContain('obligatoria');
  });

  describe('regla SLA', () => {
    const group = (response: number, resolution: number, alert: number, escalation: number) =>
      new FormGroup(
        {
          responseMinutes: new FormControl(response),
          resolutionMinutes: new FormControl(resolution),
          alertThresholdPct: new FormControl(alert),
          escalationThresholdPct: new FormControl(escalation),
        },
        { validators: slaRuleValidator() },
      );

    it('acepta una regla coherente', () => {
      expect(group(60, 480, 75, 90).errors).toBeNull();
      expect(group(60, 60, 1, 2).errors).toBeNull();
    });

    it('rechaza resolución menor que respuesta', () => {
      expect(firstError(group(120, 60, 75, 90).errors)).toContain('resolución');
    });

    it('rechaza alerta mayor o igual que escalamiento', () => {
      expect(firstError(group(60, 480, 90, 90).errors)).toContain('alerta');
    });
  });

  it('trimOrNull deja null los opcionales vacíos', () => {
    expect(trimOrNull('   ')).toBeNull();
    expect(trimOrNull(' x ')).toBe('x');
    expect(trimOrNull(null)).toBeNull();
  });

  describe('showFormError', () => {
    const error = (fieldErrors: Record<string, string[]>, message = 'Detalle'): AppError => ({
      status: 409,
      message,
      fieldErrors,
    });

    it('pone el error en el campo y no repite el mensaje general', () => {
      const form = new FormGroup({ name: new FormControl('') });
      const target = signal<string | null>('previo');
      showFormError(form, error({ name: ['Ya existe'] }), target);
      expect(form.controls.name.errors).toEqual({ server: 'Ya existe' });
      expect(target()).toBeNull();
    });

    it('sin errores por campo muestra el detalle arriba', () => {
      const form = new FormGroup({ name: new FormControl('') });
      const target = signal<string | null>(null);
      showFormError(form, error({}, 'Ya existe un tipo de cliente con el nombre: VIP'), target);
      expect(target()).toContain('VIP');
    });

    it('los campos desconocidos van arriba', () => {
      const form = new FormGroup({ name: new FormControl('') });
      const target = signal<string | null>(null);
      showFormError(form, error({ other: ['Campo raro'] }), target);
      expect(target()).toBe('Campo raro');
    });
  });

  it('formatea minutos', () => {
    expect(formatMinutes(45)).toBe('45 min');
    expect(formatMinutes(90)).toBe('1 h 30 min');
    expect(formatMinutes(1440)).toBe('1 d');
    expect(formatMinutes(0)).toBe('0 min');
  });
});
