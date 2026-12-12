import { TicketSummary } from '../models/ticket.models';
import { canManuallyAssign } from './ticket-list-page';

function ticket(overrides: Partial<TicketSummary> = {}): TicketSummary {
  return {
    id: 17,
    code: 'TCK-000017',
    title: 'Ticket de prueba',
    status: 'IN_TRIAGE',
    priority: 'HIGH',
    categoryId: 2,
    categoryName: 'Redes',
    requesterName: 'Cliente',
    technicianId: null,
    technicianName: null,
    requiresReview: false,
    resolutionDueAt: null,
    atRisk: false,
    breached: false,
    createdAt: '2026-01-01T10:00:00Z',
    updatedAt: '2026-01-01T10:00:00Z',
    ...overrides,
  };
}

describe('canManuallyAssign', () => {
  it('allows classified tickets in an assignable state without pending review', () => {
    expect(canManuallyAssign(ticket())).toBe(true);
    expect(canManuallyAssign(ticket({ status: 'REOPENED' }))).toBe(true);
  });

  it('blocks tickets awaiting review, not classified, or outside assignable states', () => {
    expect(canManuallyAssign(ticket({ requiresReview: true }))).toBe(false);
    expect(canManuallyAssign(ticket({ priority: null }))).toBe(false);
    expect(canManuallyAssign(ticket({ categoryId: null }))).toBe(false);
    expect(canManuallyAssign(ticket({ status: 'NEW' }))).toBe(false);
  });
});
