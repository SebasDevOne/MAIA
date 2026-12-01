import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { APP_CONFIG, DEFAULT_APP_CONFIG } from '@shared/util/app-config';
import { TicketDetail } from '../models/ticket.models';
import { TicketDetailStore } from './ticket-detail.store';

function ticket(status: TicketDetail['status'], extra: Partial<TicketDetail> = {}): TicketDetail {
  return {
    id: 9,
    code: 'TCK-000009',
    title: 'Sin red',
    description: 'No hay red desde la mañana',
    status,
    priorityId: null,
    priority: null,
    categoryId: null,
    categoryName: null,
    requester: { id: 1, fullName: 'Ana', email: 'a@b.co', customerId: 1, customerName: 'Acme' },
    technician: null,
    solution: null,
    requiresReview: false,
    sla: null,
    createdAt: '2026-11-29T10:00:00Z',
    updatedAt: '2026-11-29T10:00:00Z',
    resolvedAt: null,
    closedAt: null,
    actions: {
      statuses: [],
      canChangePriority: false,
      canAssign: false,
      canComment: true,
      canCommentInternally: false,
      canUseSuggestions: false,
    },
    ...extra,
  };
}

describe('TicketDetailStore', () => {
  let store: TicketDetailStore;
  let ctrl: HttpTestingController;

  beforeEach(() => {
    vi.useFakeTimers();
    TestBed.configureTestingModule({
      providers: [
        TicketDetailStore,
        provideHttpClient(),
        provideHttpClientTesting(),
        {
          provide: APP_CONFIG,
          useValue: {
            ...DEFAULT_APP_CONFIG,
            ticketPoll: { initialMs: 1000, factor: 2, maxMs: 3000, maxAttempts: 3 },
          },
        },
      ],
    });
    store = TestBed.inject(TicketDetailStore);
    ctrl = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    vi.useRealTimers();
    ctrl.verify();
  });

  const flushSections = () => {
    ctrl.match('/api/tickets/9/history').forEach((r) => r.flush([]));
    ctrl.match('/api/tickets/9/comments').forEach((r) => r.flush([]));
  };

  it('sondea con espera creciente mientras siga en NEW y para al clasificarse', () => {
    store.open(9);
    ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));
    flushSections();
    expect(store.pollState()).toBe('waiting');

    vi.advanceTimersByTime(999);
    ctrl.expectNone('/api/tickets/9');
    vi.advanceTimersByTime(1);
    ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));

    vi.advanceTimersByTime(1999);
    ctrl.expectNone('/api/tickets/9');
    vi.advanceTimersByTime(1);
    ctrl.expectOne('/api/tickets/9').flush(ticket('ASSIGNED'));
    // Cambió el estado: recarga el historial y deja de sondear.
    ctrl.expectOne('/api/tickets/9/history').flush([]);
    expect(store.pollState()).toBe('idle');
    vi.advanceTimersByTime(10_000);
    ctrl.expectNone('/api/tickets/9');
  });

  it('respeta el tope de intentos y avisa para actualizar a mano', () => {
    store.open(9);
    ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));
    flushSections();
    for (let i = 0; i < 3; i++) {
      vi.advanceTimersByTime(3000);
      ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));
    }
    expect(store.pollState()).toBe('gave-up');
    vi.advanceTimersByTime(60_000);
    ctrl.expectNone('/api/tickets/9');

    store.refreshAll();
    ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));
    flushSections();
    expect(store.pollState()).toBe('waiting');
    vi.advanceTimersByTime(1000);
    ctrl.expectOne('/api/tickets/9').flush(ticket('IN_TRIAGE'));
    ctrl.expectOne('/api/tickets/9/history').flush([]);
  });

  it('se pausa con la pestaña oculta y retoma al volver', () => {
    const visibility = vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    store.open(9);
    ctrl.expectOne('/api/tickets/9').flush(ticket('NEW'));
    flushSections();
    expect(store.pollState()).toBe('paused');
    vi.advanceTimersByTime(10_000);
    ctrl.expectNone('/api/tickets/9');

    visibility.mockReturnValue('visible');
    document.dispatchEvent(new Event('visibilitychange'));
    ctrl.expectOne('/api/tickets/9').flush(ticket('ASSIGNED'));
    ctrl.expectOne('/api/tickets/9/history').flush([]);
    expect(store.pollState()).toBe('idle');
  });

  it('un 409 al cambiar estado devuelve el mensaje y recarga el ticket', async () => {
    store.open(9);
    ctrl.expectOne('/api/tickets/9').flush(ticket('IN_PROGRESS'));
    flushSections();
    const result = store.changeStatus({ status: 'RESOLVED', solution: 'Reinicié el router' });
    ctrl
      .expectOne('/api/tickets/9/status')
      .flush(
        { status: 409, detail: 'No se puede pasar de RESOLVED a RESOLVED con tu rol' },
        { status: 409, statusText: 'Conflict' },
      );
    await vi.waitFor(() => ctrl.expectOne('/api/tickets/9').flush(ticket('RESOLVED')));
    flushSections();
    await expect(result).resolves.toMatchObject({ status: 409 });
    expect(store.ticket()?.status).toBe('RESOLVED');
  });

  it('carga sugerencias solo si el usuario puede usarlas', () => {
    store.open(9);
    const t = ticket('IN_PROGRESS');
    ctrl
      .expectOne('/api/tickets/9')
      .flush({ ...t, actions: { ...t.actions, canUseSuggestions: true } });
    flushSections();
    ctrl.expectOne('/api/tickets/9/suggestions').flush([]);
  });
});
