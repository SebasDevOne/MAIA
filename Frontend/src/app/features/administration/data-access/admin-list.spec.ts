import { HttpErrorResponse } from '@angular/common/http';
import { DestroyRef } from '@angular/core';
import { of, throwError } from 'rxjs';
import { AdminList } from './admin-list';

const destroyRef = { onDestroy: () => () => undefined } as unknown as DestroyRef;

const conflict = () =>
  throwError(
    () =>
      new HttpErrorResponse({
        status: 409,
        error: { status: 409, detail: 'La categoría tiene tickets abiertos' },
      }),
  );

describe('AdminList', () => {
  it('carga la lista', () => {
    const list = new AdminList(() => of([1, 2]), destroyRef);
    list.load();
    expect(list.items()).toEqual([1, 2]);
    expect(list.loaded()).toBe(true);
    expect(list.loading()).toBe(false);
  });

  it('tras una escritura exitosa muestra el aviso y recarga', () => {
    let calls = 0;
    const list = new AdminList(() => of([++calls]), destroyRef);
    list.load();
    let done = false;
    list.run(of(null), { success: 'Listo', done: () => (done = true) });
    expect(done).toBe(true);
    expect(list.notice()).toEqual({ tone: 'success', text: 'Listo' });
    expect(calls).toBe(2);
    expect(list.busy()).toBe(false);
  });

  it('un 409 al desactivar muestra el detalle y recarga', () => {
    let calls = 0;
    const list = new AdminList(() => of([++calls]), destroyRef);
    list.load();
    list.run(conflict(), { success: 'No debería verse' });
    expect(list.notice()).toEqual({ tone: 'danger', text: 'La categoría tiene tickets abiertos' });
    expect(calls).toBe(2);
  });

  it('con failed el error va al formulario y no arriba', () => {
    const list = new AdminList(() => of([]), destroyRef);
    let message = '';
    list.run(conflict(), { success: 'x', failed: (e) => (message = e.message) });
    expect(message).toBe('La categoría tiene tickets abiertos');
    expect(list.notice()).toBeNull();
  });
});
