import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { TechnicianLoad } from '@shared/domain/models';
import { ReportSummary } from '../models/report.models';
import { DashboardStore } from './dashboard.store';
import { ReportService } from './report.service';

describe('DashboardStore', () => {
  let store: DashboardStore;
  let summary$: Subject<ReportSummary>;
  let technicians$: Subject<TechnicianLoad[]>;
  const api = { summary: vi.fn(), technicians: vi.fn() };
  const summary: ReportSummary = {
    totalTickets: 1,
    openTickets: 1,
    atRisk: 0,
    breached: 0,
    unassignedOpen: 1,
    pendingReviews: 0,
    suggestionsAccepted: 0,
    suggestionsRejected: 0,
    byStatus: { NEW: 1 },
    byPriority: {},
  };

  beforeEach(() => {
    vi.clearAllMocks();
    summary$ = new Subject<ReportSummary>();
    technicians$ = new Subject<TechnicianLoad[]>();
    api.summary.mockReturnValue(summary$);
    api.technicians.mockReturnValue(technicians$);
    TestBed.configureTestingModule({
      providers: [DashboardStore, { provide: ReportService, useValue: api }],
    });
    store = TestBed.inject(DashboardStore);
  });

  it('mantiene los estados independientes y permite reintentar una sección con error', () => {
    store.load();
    expect(store.summaryLoading()).toBe(true);
    expect(store.techniciansLoading()).toBe(true);
    summary$.next(summary);
    technicians$.error(new HttpErrorResponse({ status: 503 }));
    expect(store.summary()).toEqual(summary);
    expect(store.summaryLoading()).toBe(false);
    expect(store.techniciansError()?.status).toBe(503);
    expect(store.techniciansLoading()).toBe(false);

    const retry$ = new Subject<TechnicianLoad[]>();
    api.technicians.mockReturnValue(retry$);
    store.loadTechnicians();
    expect(store.techniciansError()).toBeNull();
    retry$.next([]);
    expect(store.technicians()).toEqual([]);
    expect(api.summary).toHaveBeenCalledTimes(1);
  });

  it('cancela consultas anteriores para que una respuesta antigua no sobrescriba el resumen', () => {
    store.loadSummary();
    const old = summary$;
    const fresh = new Subject<ReportSummary>();
    api.summary.mockReturnValue(fresh);
    store.loadSummary();
    fresh.next({ ...summary, totalTickets: 9 });
    old.next(summary);
    expect(store.summary()?.totalTickets).toBe(9);
  });
});
