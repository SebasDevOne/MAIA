import { TestBed } from '@angular/core/testing';
import { StatusChangeRequest } from '../models/ticket.models';
import { StatusActions } from './status-actions';

describe('StatusActions', () => {
  function render(statuses: string[]) {
    const fixture = TestBed.createComponent(StatusActions);
    fixture.componentRef.setInput('statuses', statuses);
    const emitted: StatusChangeRequest[] = [];
    fixture.componentInstance.changeStatus.subscribe((e) => emitted.push(e));
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const click = (text: string) => {
      const btn = [...el.querySelectorAll('button')].find((b) => b.textContent?.includes(text));
      btn!.click();
      fixture.detectChanges();
    };
    const type = (id: string, value: string) => {
      const input = el.querySelector<HTMLInputElement | HTMLTextAreaElement>(`#${id}`)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    };
    return { el, click, type, emitted, fixture };
  }

  it('no muestra nada si el servidor no permite transiciones', () => {
    const { el } = render([]);
    expect(el.querySelector('section')).toBeNull();
  });

  it('pinta un botón por cada estado de actions.statuses', () => {
    const { el } = render(['IN_PROGRESS']);
    expect(el.textContent).toContain('Iniciar atención');
    expect(el.querySelectorAll('section button').length).toBe(1);
  });

  it('resolver exige la solución de al menos 10 caracteres', () => {
    const { click, type, emitted, el } = render(['RESOLVED']);
    click('Marcar como resuelto');
    type('solution', 'corta');
    click('Confirmar');
    expect(emitted).toEqual([]);
    expect(el.textContent).toContain('al menos 10');
    type('solution', '  Se cambió el cable de red  ');
    click('Confirmar');
    expect(emitted).toEqual([{ status: 'RESOLVED', solution: 'Se cambió el cable de red' }]);
  });

  it('reabrir exige motivo', () => {
    const { click, type, emitted } = render(['REOPENED']);
    click('Reabrir ticket');
    click('Confirmar');
    expect(emitted).toEqual([]);
    type('reason', 'El cliente reporta que volvió a fallar');
    click('Confirmar');
    expect(emitted).toEqual([
      { status: 'REOPENED', reason: 'El cliente reporta que volvió a fallar' },
    ]);
  });

  it('cerrar no pide datos', () => {
    const { click, emitted } = render(['CLOSED']);
    click('Cerrar ticket');
    click('Confirmar');
    expect(emitted).toEqual([{ status: 'CLOSED' }]);
  });
});
