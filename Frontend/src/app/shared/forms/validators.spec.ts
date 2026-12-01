import { FormControl } from '@angular/forms';
import {
  codePointLength,
  EMAIL_REGISTER,
  firstError,
  numberRule,
  PASSWORD_REQUIREMENTS,
  passwordPolicy,
  textRule,
} from './validators';

const check = (validator: ReturnType<typeof textRule>, value: unknown) =>
  firstError(validator(new FormControl(value)));

describe('validators', () => {
  it('cuenta por puntos de código', () => {
    expect(codePointLength('ñandú')).toBe(5);
    expect(codePointLength('a\u{1F600}b')).toBe(3);
  });

  describe('textRule', () => {
    const title = textRule('El título', { required: true, min: 5, max: 120, noNull: true });

    it('valida sobre el valor recortado', () => {
      expect(check(title, '    ')).toContain('obligatorio');
      expect(check(title, '  abcd  ')).toContain('al menos 5');
      expect(check(title, '  abcde  ')).toBeNull();
    });

    it('rechaza exceso y el carácter nulo', () => {
      expect(check(title, 'x'.repeat(121))).toContain('máximo 120');
      expect(check(title, 'hola\u0000mundo')).toContain('nulos');
    });

    it('opcional vacío es válido; patrón unicode con flag u', () => {
      const name = textRule('El nombre', {
        max: 80,
        pattern: /^[\p{L}0-9][\p{L}0-9 .,&/()_-]*$/u,
      });
      expect(check(name, '')).toBeNull();
      expect(check(name, 'Redes y telecomunicación')).toBeNull();
      expect(check(name, '-Redes')).toContain('formato');
    });
  });

  describe('contraseña de registro', () => {
    const v = passwordPolicy();
    it('acepta una que cumple y rechaza las demás', () => {
      expect(v(new FormControl('Segura.Clave2026'))).toBeNull();
      expect(v(new FormControl('corta1A!'))).not.toBeNull();
      expect(v(new FormControl('sinmayusculas1!x'))).not.toBeNull();
      expect(v(new FormControl('Contraseña1!xx'))).not.toBeNull(); // ñ no está permitida
      expect(firstError(v(new FormControl('')))).toContain('obligatoria');
    });

    it('los requisitos en vivo coinciden con la política', () => {
      const ok = 'Segura.Clave2026';
      expect(PASSWORD_REQUIREMENTS.every((r) => r.test(ok))).toBe(true);
      const failing = PASSWORD_REQUIREMENTS.filter((r) => !r.test('abc')).map((r) => r.id);
      expect(failing).toEqual(['length', 'upper', 'digit', 'symbol']);
    });
  });

  it('correo de registro', () => {
    expect(EMAIL_REGISTER.test('ana@acme.com')).toBe(true);
    expect(EMAIL_REGISTER.test('ana@acme')).toBe(false);
  });

  describe('numberRule', () => {
    const factor = numberRule('El factor', { required: true, min: 0.01, max: 1.5, maxDecimals: 2 });
    it('aplica rango y decimales', () => {
      expect(firstError(factor(new FormControl('1.25')))).toBeNull();
      expect(firstError(factor(new FormControl('1.255')))).toContain('decimales');
      expect(firstError(factor(new FormControl(2)))).toContain('menor o igual');
      expect(firstError(factor(new FormControl('')))).toContain('obligatorio');
    });
    it('enteros', () => {
      const level = numberRule('El nivel', { integer: true, min: 1, max: 3 });
      expect(firstError(level(new FormControl(2.5)))).toContain('entero');
      expect(firstError(level(new FormControl(null)))).toBeNull();
    });
  });
});
