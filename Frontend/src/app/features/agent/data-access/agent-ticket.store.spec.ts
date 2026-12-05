import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { CatalogService } from '@shared/data-access/catalog.service';
import { TicketDetail } from '@shared/domain/ticket-detail';
import { of, throwError } from 'rxjs';
import { AgentService } from './agent.service';
import { AgentTicketStore } from './agent-ticket.store';

describe('AgentTicketStore', () => {
  const ticket: TicketDetail = {
    id: 1,
    code: 'TCK-1',
    title: 'Ticket',
    description: 'Descripción',
    status: 'IN_TRIAGE',
    priorityId: 1,
    priority: 'LOW',
    categoryId: 2,
    categoryName: 'Redes',
    requester: {
      id: 1,
      fullName: 'Cliente',
      email: 'cliente@example.com',
      customerId: null,
      customerName: null,
    },
    technician: null,
    solution: null,
    requiresReview: false,
    sla: null,
    createdAt: '',
    updatedAt: '',
    resolvedAt: null,
    closedAt: null,
    actions: {
      statuses: [],
      canChangePriority: true,
      canAssign: true,
      canComment: true,
      canCommentInternally: true,
      canUseSuggestions: false,
    },
  };
  let store: AgentTicketStore;
  const api = {
    ticket: vi.fn(),
    decisions: vi.fn(),
    review: vi.fn(),
    assign: vi.fn(),
  };
  const catalog = {
    categories: vi.fn(),
    priorities: vi.fn(),
    technicians: vi.fn(),
  };

  beforeEach(() => {
    vi.clearAllMocks();
    api.ticket.mockReturnValue(of(ticket));
    api.decisions.mockReturnValue(of([]));
    api.assign.mockReturnValue(of(undefined));
    catalog.categories.mockReturnValue(of([]));
    catalog.priorities.mockReturnValue(of([]));
    catalog.technicians.mockReturnValue(of([]));
    TestBed.configureTestingModule({
      providers: [
        AgentTicketStore,
        { provide: AgentService, useValue: api },
        { provide: CatalogService, useValue: catalog },
      ],
    });
    store = TestBed.inject(AgentTicketStore);
  });

  it('refresca expediente y carga de técnicos después de asignar', () => {
    store.open(1);
    store.assign(4);
    expect(api.assign).toHaveBeenCalledWith(1, 4);
    expect(api.ticket).toHaveBeenCalledTimes(2);
    expect(catalog.technicians).toHaveBeenCalledTimes(2);
    expect(store.success()).toContain('asignación');
  });

  it('expone el conflicto de revisión y recarga el estado actual', () => {
    api.review.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { detail: 'El ticket cambió.' },
          }),
      ),
    );
    store.open(1);
    store.review(5, { action: 'CONFIRMED' });
    expect(store.actionError()?.message).toBe('El ticket cambió.');
    expect(api.ticket).toHaveBeenCalledTimes(2);
    expect(store.busy()).toBe(false);
  });
});
