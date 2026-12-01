import { HttpErrorResponse, HttpHeaders } from '@angular/common/http';
import { firstFieldError, hasFieldErrors, toAppError } from './app-error';

function httpError(status: number, error: unknown, headers?: Record<string, string>) {
  return new HttpErrorResponse({ status, error, headers: new HttpHeaders(headers ?? {}) });
}

describe('toAppError', () => {
  it('sin conexión (0) da mensaje de red', () => {
    const e = toAppError(httpError(0, new ProgressEvent('error')));
    expect(e.status).toBe(0);
    expect(e.message).toContain('No hay conexión');
    expect(e.fieldErrors).toEqual({});
  });

  it('400 con errores por campo los conserva y usa el detail', () => {
    const e = toAppError(
      httpError(400, {
        type: 'about:blank',
        title: 'Bad Request',
        status: 400,
        detail: 'Hay campos con datos invalidos',
        errors: { title: ['El titulo es obligatorio'], description: ['Muy corta', 'Otra'] },
      }),
    );
    expect(e.message).toBe('Hay campos con datos invalidos');
    expect(firstFieldError(e, 'title')).toBe('El titulo es obligatorio');
    expect(e.fieldErrors['description']).toEqual(['Muy corta', 'Otra']);
    expect(hasFieldErrors(e)).toBe(true);
  });

  it('400 sin campos deja solo el detail', () => {
    const e = toAppError(httpError(400, { status: 400, detail: 'El orden debe ser recent' }));
    expect(e.message).toBe('El orden debe ser recent');
    expect(hasFieldErrors(e)).toBe(false);
  });

  it('descarta valores de errors que no son texto', () => {
    const e = toAppError(
      httpError(400, { detail: 'x', errors: { a: [1, null, 'ok'], b: 3, c: 'solo' } }),
    );
    expect(e.fieldErrors).toEqual({ a: ['ok'], c: ['solo'] });
  });

  it('401 de login muestra el detail del servidor', () => {
    const e = toAppError(httpError(401, { status: 401, detail: 'Credenciales invalidas' }));
    expect(e.message).toBe('Credenciales invalidas');
  });

  it('403 usa el detail o un mensaje de permiso', () => {
    expect(toAppError(httpError(403, { detail: 'Acceso denegado' })).message).toBe(
      'Acceso denegado',
    );
    expect(toAppError(httpError(403, null)).message).toContain('permiso');
  });

  it('404 y 409 respetan el detail', () => {
    expect(toAppError(httpError(404, { detail: 'Ticket 9 no encontrado' })).message).toBe(
      'Ticket 9 no encontrado',
    );
    expect(toAppError(httpError(409, { detail: 'Transicion no permitida' })).message).toBe(
      'Transicion no permitida',
    );
  });

  it('429 lee Retry-After en segundos', () => {
    const e = toAppError(
      httpError(429, { detail: 'Demasiados intentos' }, { 'Retry-After': '840' }),
    );
    expect(e.status).toBe(429);
    expect(e.retryAfterSeconds).toBe(840);
  });

  it('429 sin cabecera no inventa espera', () => {
    expect(toAppError(httpError(429, null)).retryAfterSeconds).toBeUndefined();
  });

  it('5xx nunca muestra detalles técnicos', () => {
    const e = toAppError(httpError(500, { detail: 'NullPointerException en X' }));
    expect(e.message).toContain('error en el servidor');
    expect(toAppError(httpError(503, 'Service Unavailable')).message).toContain('servidor');
  });

  it('cuerpo HTML (proxy caído) da el mensaje genérico', () => {
    const e = toAppError(httpError(502, '<html><body>Bad Gateway</body></html>'));
    expect(e.status).toBe(502);
    expect(e.message).toContain('servidor');
    expect(toAppError(httpError(404, '<html>Not found</html>')).message).toContain(
      'No encontramos',
    );
  });

  it('un error que no es HTTP queda como inesperado', () => {
    const e = toAppError(new Error('boom'));
    expect(e.status).toBe(-1);
    expect(e.message).toContain('inesperado');
  });
});
