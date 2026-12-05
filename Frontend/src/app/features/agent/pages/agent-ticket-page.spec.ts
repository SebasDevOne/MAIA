import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AgentTicketStore } from '../data-access/agent-ticket.store';
import { AgentTicketPage } from './agent-ticket-page';

describe('AgentTicketPage', () => {
  it('solo envía una asignación con un técnico disponible, con cupo y distinto del actual', () => {
    const store = {
      open: vi.fn(),
      reload: vi.fn(),
      assign: vi.fn(),
      review: vi.fn(),
      loading: signal(false),
      busy: signal(false),
      error: signal(null),
      actionError: signal(null),
      success: signal(null),
      ticket: signal({
        id: 1,
        code: 'TCK-1',
        title: 'Ticket',
        description: 'Descripción',
        status: 'ASSIGNED',
        priority: 'LOW',
        categoryName: 'Redes',
        technician: { id: 1, fullName: 'Actual' },
        actions: { canAssign: true },
      }),
      decisions: signal([]),
      technicians: signal([
        { userId: 1, fullName: 'Actual', available: true, currentLoad: 1, maxCapacity: 5 },
        { userId: 2, fullName: 'Lleno', available: true, currentLoad: 5, maxCapacity: 5 },
        { userId: 3, fullName: 'Disponible', available: true, currentLoad: 1, maxCapacity: 5 },
      ]),
    };
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AgentTicketStore, useValue: store }],
    });
    const fixture = TestBed.createComponent(AgentTicketPage);
    fixture.componentRef.setInput('id', 1);
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    const select = el.querySelector<HTMLSelectElement>('#agent-technician')!;
    const submit = () => {
      el.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    submit();
    expect(store.assign).not.toHaveBeenCalled();
    expect(el.textContent).toContain('Selecciona un técnico disponible y con cupo');
    expect(select.options[1].disabled).toBe(true);
    expect(select.options[2].disabled).toBe(true);
    select.selectedIndex = 3;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    submit();
    expect(store.assign).toHaveBeenCalledWith(3);
  });
});
