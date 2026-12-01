import { AbstractControl, FormGroup } from '@angular/forms';

/**
 * Pone los errores por campo del servidor (`errors` del ProblemDetail) en los controles del
 * formulario con la clave `server`. Devuelve los campos que no se pudieron ubicar, para mostrarlos
 * arriba del formulario.
 */
export function applyServerErrors(
  form: FormGroup,
  fieldErrors: Record<string, string[]>,
): string[] {
  const unplaced: string[] = [];
  for (const [field, messages] of Object.entries(fieldErrors)) {
    const control: AbstractControl | null = form.get(field);
    const message = messages[0];
    if (control && message) {
      control.setErrors({ ...(control.errors ?? {}), server: message });
      control.markAsTouched();
    } else if (message) {
      unplaced.push(message);
    }
  }
  return unplaced;
}

/** Marca todo como tocado y lleva el foco al primer control inválido. */
export function focusFirstInvalid(form: FormGroup, host: HTMLElement): void {
  form.markAllAsTouched();
  queueMicrotask(() => {
    const el = host.querySelector<HTMLElement>('[aria-invalid="true"]');
    el?.focus();
  });
}
