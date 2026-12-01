import { HttpErrorResponse } from '@angular/common/http';

/** Error de la API ya normalizado. Los componentes trabajan con esto, nunca con `error.error`. */
export interface AppError {
  status: number;
  message: string;
  fieldErrors: Record<string, string[]>;
  retryAfterSeconds?: number;
}

/** Cuerpo `application/problem+json` que devuelve el backend. */
export interface ApiProblem {
  type: string;
  title: string;
  status: number;
  detail: string;
  instance?: string;
  errors?: Record<string, string[]>;
}

const GENERIC: Record<number, string> = {
  0: 'No hay conexión con el servidor. Revisa tu red e inténtalo de nuevo.',
  400: 'Hay datos inválidos en la solicitud.',
  401: 'Tu sesión terminó. Inicia sesión de nuevo.',
  403: 'No tienes permiso para realizar esta acción.',
  404: 'No encontramos lo que buscas.',
  405: 'Operación no permitida.',
  409: 'La operación choca con el estado actual. Recarga los datos.',
  429: 'Demasiados intentos. Espera un momento.',
};

const SERVER_ERROR = 'Ocurrió un error en el servidor. Inténtalo más tarde.';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function readFieldErrors(value: unknown): Record<string, string[]> {
  if (!isRecord(value)) return {};
  const out: Record<string, string[]> = {};
  for (const [field, messages] of Object.entries(value)) {
    if (Array.isArray(messages)) {
      const texts = messages.filter((m): m is string => typeof m === 'string' && m.length > 0);
      if (texts.length) out[field] = texts;
    } else if (typeof messages === 'string' && messages.length) {
      out[field] = [messages];
    }
  }
  return out;
}

function readRetryAfter(error: HttpErrorResponse): number | undefined {
  const raw = error.headers?.get('Retry-After');
  if (!raw) return undefined;
  const seconds = Number(raw);
  if (Number.isFinite(seconds) && seconds >= 0) return Math.ceil(seconds);
  const date = Date.parse(raw);
  if (Number.isNaN(date)) return undefined;
  return Math.max(0, Math.ceil((date - Date.now()) / 1000));
}

function genericMessage(status: number): string {
  if (status >= 500) return SERVER_ERROR;
  return GENERIC[status] ?? 'No se pudo completar la operación.';
}

/** Convierte cualquier error HTTP (ProblemDetail, HTML de un proxy caído, sin red...) en `AppError`. */
export function toAppError(error: unknown): AppError {
  if (!(error instanceof HttpErrorResponse)) {
    return {
      status: -1,
      message: 'Ocurrió un error inesperado en la aplicación.',
      fieldErrors: {},
    };
  }
  const status = error.status;
  const body: unknown = error.error;
  let message = genericMessage(status);
  let fieldErrors: Record<string, string[]> = {};

  // En 5xx no se muestran detalles técnicos; en el resto se respeta el detail del servidor tal cual.
  if (status > 0 && status < 500 && isRecord(body)) {
    const detail = body['detail'];
    if (typeof detail === 'string' && detail.trim()) message = detail;
    fieldErrors = readFieldErrors(body['errors']);
  }

  const result: AppError = { status, message, fieldErrors };
  const retryAfter = status === 429 ? readRetryAfter(error) : undefined;
  if (retryAfter !== undefined) result.retryAfterSeconds = retryAfter;
  return result;
}

/** Primer mensaje de un campo, para pintarlo junto al control. */
export function firstFieldError(error: AppError, field: string): string | null {
  return error.fieldErrors[field]?.[0] ?? null;
}

export function hasFieldErrors(error: AppError): boolean {
  return Object.keys(error.fieldErrors).length > 0;
}
