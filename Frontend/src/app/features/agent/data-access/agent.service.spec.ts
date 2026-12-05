import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AgentService } from './agent.service';

describe('AgentService', () => {
  let service: AgentService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AgentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lee decisiones pendientes con paginación y total del encabezado', () => {
    let total = 0;
    service.pending({ page: 2, size: 20 }).subscribe((page) => (total = page.total));
    const request = http.expectOne((req) => req.url === '/api/agent/decisions/pending');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('20');
    request.flush([], { headers: { 'X-Total-Count': '41' } });
    expect(total).toBe(41);
  });

  it('consulta expediente y envía la revisión y la asignación al contrato correcto', () => {
    service.decisions(7).subscribe();
    const decisions = http.expectOne((req) => req.url === '/api/agent/decisions');
    expect(decisions.request.params.get('ticketId')).toBe('7');
    decisions.flush([]);

    service.ticket(7).subscribe();
    http.expectOne('/api/tickets/7').flush({});

    service.review(8, { action: 'CORRECTED', categoryId: 3, priorityId: 4 }).subscribe();
    const review = http.expectOne('/api/agent/decisions/8/review');
    expect(review.request.method).toBe('PUT');
    expect(review.request.body).toEqual({ action: 'CORRECTED', categoryId: 3, priorityId: 4 });
    review.flush(null);

    service.assign(7, 9).subscribe();
    const assignment = http.expectOne('/api/agent/tickets/7/assignment');
    expect(assignment.request.method).toBe('POST');
    expect(assignment.request.body).toEqual({ technicianId: 9 });
    assignment.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('lee y actualiza cada ajuste con un valor de texto', () => {
    service.settings().subscribe();
    http.expectOne('/api/agent/settings').flush([]);
    service.updateSetting('CONFIDENCE_THRESHOLD', '0.95').subscribe();
    const request = http.expectOne('/api/agent/settings/CONFIDENCE_THRESHOLD');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({ value: '0.95' });
    request.flush({
      key: 'CONFIDENCE_THRESHOLD',
      value: '0.95',
      description: null,
      updatedAt: null,
    });
  });
});
