import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AppError } from '@core/http/app-error';
import { TechnicianLoad } from '@shared/domain/models';
import { ReportSummary } from '../models/report.models';
import { DashboardStore } from '../data-access/dashboard.store';
import { DashboardPage } from './dashboard-page';

describe('DashboardPage', () => {
  function render() {
    const store = {
      summary: signal<ReportSummary | null>(null),
      summaryLoading: signal(true),
      summaryError: signal<AppError | null>(null),
      technicians: signal<TechnicianLoad[] | null>(null),
      techniciansLoading: signal(true),
      techniciansError: signal<AppError | null>(null),
      load: vi.fn(),
      loadSummary: vi.fn(),
      loadTechnicians: vi.fn(),
    };
    TestBed.configureTestingModule({ providers: [{ provide: DashboardStore, useValue: store }] });
    const fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
    return { fixture, store, el: fixture.nativeElement as HTMLElement };
  }

  it('muestra métricas, distribución y la carga disponible del técnico', () => {
    const { fixture, store, el } = render();
    expect(store.load).toHaveBeenCalledOnce();
    expect(el.querySelectorAll('app-loading').length).toBe(2);
    store.summary.set({
      totalTickets: 10,
      openTickets: 4,
      atRisk: 2,
      breached: 1,
      unassignedOpen: 1,
      pendingReviews: 3,
      suggestionsAccepted: 5,
      suggestionsRejected: 6,
      byStatus: { NEW: 2 },
      byPriority: { HIGH: 4 },
    });
    store.technicians.set([
      {
        userId: 5,
        fullName: 'Ana',
        supportLevel: 2,
        currentLoad: 3,
        maxCapacity: 5,
        available: false,
      },
    ]);
    store.summaryLoading.set(false);
    store.techniciansLoading.set(false);
    fixture.detectChanges();
    expect(el.textContent).toContain('Tickets totales');
    expect(el.textContent).toContain('10');
    expect(el.textContent).toContain('Nuevo');
    expect(el.textContent).toContain('Alta');
    expect(el.textContent).toContain('Ana');
    expect(el.textContent).toContain('No disponible');
    expect(el.textContent).toContain('pueden incluir tickets resueltos');
    [...el.querySelectorAll('button')]
      .find((button) => button.textContent?.includes('Actualizar'))!
      .click();
    expect(store.load).toHaveBeenCalledTimes(2);
  });

  it('presenta cero tickets, lista vacía y permite reintentar errores independientes', () => {
    const { fixture, store, el } = render();
    store.summary.set({
      totalTickets: 0,
      openTickets: 0,
      atRisk: 0,
      breached: 0,
      unassignedOpen: 0,
      pendingReviews: 0,
      suggestionsAccepted: 0,
      suggestionsRejected: 0,
      byStatus: {},
      byPriority: {},
    });
    store.technicians.set([]);
    store.summaryLoading.set(false);
    store.techniciansLoading.set(false);
    fixture.detectChanges();
    expect(el.textContent).toContain('No hay tickets registrados');
    expect(el.textContent).toContain('No hay técnicos activos');

    store.summaryError.set({ status: 503, message: 'Error resumen', fieldErrors: {} });
    store.techniciansError.set({ status: 503, message: 'Error técnicos', fieldErrors: {} });
    fixture.detectChanges();
    const buttons = el.querySelectorAll<HTMLButtonElement>('app-error-state button');
    expect(buttons.length).toBe(2);
    buttons[0].click();
    buttons[1].click();
    expect(store.loadSummary).toHaveBeenCalledOnce();
    expect(store.loadTechnicians).toHaveBeenCalledOnce();
  });
});
