import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ReportSummary } from '../models/report.models';
import { ReportService } from './report.service';

describe('ReportService', () => {
  let service: ReportService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ReportService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('consulta el resumen completo sin filtros no soportados', () => {
    const summary: ReportSummary = {
      totalTickets: 10,
      openTickets: 5,
      atRisk: 2,
      breached: 1,
      unassignedOpen: 1,
      pendingReviews: 3,
      suggestionsAccepted: 4,
      suggestionsRejected: 2,
      byStatus: { NEW: 1, RESOLVED: 5 },
      byPriority: { HIGH: 3 },
    };
    let result: ReportSummary | undefined;
    service.summary().subscribe((value) => (result = value));
    const request = http.expectOne('/api/reports/summary');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.keys()).toEqual([]);
    request.flush(summary);
    expect(result).toEqual(summary);
  });

  it('reutiliza el catálogo sin cachear la carga de técnicos', () => {
    let loads: number[] = [];
    service.technicians().subscribe((list) => (loads = list.map((item) => item.currentLoad)));
    const request = http.expectOne('/api/reports/technicians');
    expect(request.request.method).toBe('GET');
    request.flush([
      {
        userId: 7,
        fullName: 'Ana',
        supportLevel: 2,
        maxCapacity: 5,
        currentLoad: 3,
        available: true,
      },
    ]);
    expect(loads).toEqual([3]);

    service.technicians().subscribe();
    http.expectOne('/api/reports/technicians').flush([]);
  });
});
